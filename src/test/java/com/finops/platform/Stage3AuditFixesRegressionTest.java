package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finops.platform.audit.AuditEventRepository;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.KillSwitchService;
import com.finops.platform.execution.LocalExchangeSimulator;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.ledger.CostBasisAndPnlService;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.ledger.TradeRepository;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import com.finops.platform.risk.RiskLimit;
import com.finops.platform.risk.RiskLimitRepository;
import com.finops.platform.risk.RiskManagementService;
import com.finops.platform.risk.VarMethod;
import com.finops.platform.security.AesGcmEncryptionService;
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.PlatformUserRepository;
import com.finops.platform.security.TotpMfaService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import quickfix.field.LeavesQty;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestUserBootstrap.class, TestMfaHelper.class})
class Stage3AuditFixesRegressionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InstrumentRepository instrumentRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @Autowired
    private TradeIngestionService tradeIngestionService;

    @Autowired
    private TradeRepository tradeRepository;

    @Autowired
    private CostBasisAndPnlService pnlService;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TotpMfaService mfaService;

    @Autowired
    private OrderExecutionService executionService;

    @Autowired
    private LocalExchangeSimulator exchangeSimulator;

    @Autowired
    private RiskLimitRepository riskLimitRepository;

    @Autowired
    private RiskManagementService riskManagementService;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private KillSwitchService killSwitchService;

    @Autowired
    private com.finops.platform.workflow.MakerCheckerService makerCheckerService;

    @Autowired
    private TestMfaHelper testMfaHelper;

    @AfterEach
    void cleanup() {
        killSwitchService.resetKillSwitch();
    }

    @Test
    void enforcesTenantIsolationOnRestAndFixesAmendFifoDoubleCounting() throws Exception {
        Instant t0 = Instant.parse("2026-12-10T10:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        instrumentRepository.save(new Instrument("INST-AUD", "AUD", "US0000000111", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        accountRepository.save(new Account("ACC-T1-AUD", "Tenant 1 Book", "USD", "TENANT-1", bt));
        counterpartyRepository.save(new Counterparty("CP-AUD", "Broker AUD", "5493001KJTIIGC8Y1R77", bt));

        if (!userRepository.existsById("t2_trader")) {
            userRepository.save(new PlatformUser("t2_trader", passwordEncoder.encode("pass123"), "TRADER", "TENANT-2", true, bt));
        }

        // AUD-01: Cross-tenant trade booking & replay blocked with 403
        mockMvc.perform(post("/api/v1/trades")
                        .with(httpBasic("t2_trader", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tradeId":"TRD-CROSS-1","accountId":"ACC-T1-AUD","instrumentId":"INST-AUD",
                                  "counterpartyId":"CP-AUD","side":"BUY","quantity":10,"price":100.00,
                                  "eventTime":"2026-12-10T10:00:00Z","sourceSystem":"OMS"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/positions/replay")
                        .with(httpBasic("t2_trader", "pass123"))
                        .param("accountId", "ACC-T1-AUD")
                        .param("asOfEventTime", Instant.now().toString())
                        .param("asOfRecordedTime", Instant.now().toString()))
                .andExpect(status().isForbidden());

        // AUD-02: Amend trade (via maker-checker) does NOT double-count in FIFO P&L
        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-AUD-1", "ACC-T1-AUD", "INST-AUD", "CP-AUD", Side.BUY,
                new BigDecimal("100"), new BigDecimal("50.00"), t0, "OMS", null), "trader1");
        String amendPayload = objectMapper.writeValueAsString(new TradeIngestionService.RecordTradeCommand(
                "TRD-AUD-1-AMD", "ACC-T1-AUD", "INST-AUD", "CP-AUD", Side.BUY,
                new BigDecimal("150"), new BigDecimal("52.00"), t0.plusSeconds(10), "OMS", null));
        var amendReq = makerCheckerService.submit("TRADE_AMEND", "TRD-AUD-1", amendPayload, "ops_maker");
        makerCheckerService.decide(amendReq.getRequestId(), true, "ops_checker", "Fix qty");

        var trades = tradeRepository.findForAccountBitemporalReplay("ACC-T1-AUD", Instant.now(), Instant.now());
        var pnl = pnlService.calculateFifo(trades, new BigDecimal("54.00"));
        assertThat(pnl.openQuantity()).isEqualByComparingTo("150");
        assertThat(pnl.averageCostBasis()).isEqualByComparingTo("52.00000000");

        // AUD-06: TRADE_CANCEL approval automatically cancels trade in ledger
        String appResp = mockMvc.perform(post("/api/v1/approvals")
                        .with(httpBasic("ops_maker", "change-me-maker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestType\":\"TRADE_CANCEL\",\"entityId\":\"TRD-AUD-1-AMD\",\"payload\":\"Error\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String reqId = objectMapper.readTree(appResp).get("requestId").asText();

        int checkerCode = testMfaHelper.ensureEnrolledAndGetCode("ops_checker");
        mockMvc.perform(post("/api/v1/approvals/" + reqId + "/decide")
                        .with(httpBasic("ops_checker", "change-me-checker"))
                        .header("X-MFA-Code", checkerCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approve\":true,\"reason\":\"Confirmed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        assertThat(tradeRepository.findByTradeIdOrderByLedgerSeqAsc("TRD-AUD-1-AMD").getFirst().getStatus())
                .isEqualTo("CANCELLED");

        // AUD-13: Paginated audit endpoint
        mockMvc.perform(get("/api/v1/audit")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void enforcesMfaFixesSimulatorSideAndLeavesQtyAndLogsVarLimitBreach() throws Exception {
        Instant t0 = Instant.parse("2026-12-10T10:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        if (!instrumentRepository.existsById("INST-SIM")) {
            instrumentRepository.save(new Instrument("INST-SIM", "SIM", "US0000000222", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        }
        if (!accountRepository.existsById("ACC-SIM")) {
            accountRepository.save(new Account("ACC-SIM", "Sim Book", "USD", "TENANT-1", bt));
        }
        if (!counterpartyRepository.existsById("NASDAQ")) {
            counterpartyRepository.save(new Counterparty("NASDAQ", "NASDAQ Exchange", "5493001KJTIIGC8Y1R00", bt));
        }

        // AUD-05: SELL order partial fill reports Side.SELL ('2') and LeavesQty=60
        var sellOrder = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "CLI-SIM-SELL", "ACC-SIM", "INST-SIM", Side.SELL,
                new BigDecimal("100"), new BigDecimal("100.00"), new BigDecimal("100.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        var report = exchangeSimulator.simulateFill(sellOrder.getOrderId(), "NASDAQ",
                new BigDecimal("40"), new BigDecimal("100.50"), "trader1");
        assertThat(report.getSide().getValue()).isEqualTo(quickfix.field.Side.SELL);
        assertThat(report.getDouble(LeavesQty.FIELD)).isEqualTo(60.0);

        // AUD-07: RiskLimit.maxVar99 breach is audited
        riskLimitRepository.save(new RiskLimit("LIM-SIM", "ACC-SIM", new BigDecimal("1000000"), 1.0,
                new BigDecimal("100.0000"), "USD", bt));
        riskManagementService.runAndPersistVar("ACC-SIM", VarMethod.PARAMETRIC, 1_000_000.0,
                new double[]{0.02, -0.03, 0.015, -0.025, 0.01}, 0.99, 1, null, null, "USD", "compliance1");
        assertThat(auditEventRepository.findAllByOrderBySeqNoAsc().stream()
                .anyMatch(e -> "RISK_VAR_LIMIT_BREACHED".equals(e.getAction()))).isTrue();

        // AUD-03: Kill switch activation requires authorised role (no MFA), while reset requires MFA + different approver
        String keyB64 = Base64.getEncoder().encodeToString(new byte[32]);
        var enc = new AesGcmEncryptionService(keyB64);
        String secret = mfaService.generateSecretBase32();
        PlatformUser mfaUser = new PlatformUser("mfa_admin", passwordEncoder.encode("pass123"), "ADMIN", "ALL", true, bt);
        mfaUser.configureMfa(enc.encrypt(secret));
        userRepository.save(mfaUser);

        mockMvc.perform(post("/api/v1/execution/kill-switch/activate")
                        .with(httpBasic("mfa_admin", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"test\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/execution/kill-switch/reset")
                        .with(httpBasic("mfa_admin", "pass123")))
                .andExpect(status().isForbidden());
    }
}
