package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.connectors.FixOrderGateway;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.execution.OrderState;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.ledger.TradeRepository;
import com.finops.platform.reconciliation.ExternalConfirmation;
import com.finops.platform.reconciliation.ReconciliationEngineService;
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
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.PlatformUserRepository;
import com.finops.platform.surveillance.CaseStatus;
import com.finops.platform.surveillance.SurveillanceDetector;
import com.finops.platform.surveillance.SurveillanceService;
import com.finops.platform.workflow.MakerCheckerService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import quickfix.SessionID;
import quickfix.field.AvgPx;
import quickfix.field.ClOrdID;
import quickfix.field.CumQty;
import quickfix.field.ExecID;
import quickfix.field.ExecType;
import quickfix.field.LastPx;
import quickfix.field.LastQty;
import quickfix.field.LeavesQty;
import quickfix.field.OrdStatus;
import quickfix.field.OrderID;
import quickfix.fix44.ExecutionReport;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestUserBootstrap.class, TestMfaHelper.class})
class Batch1AuditFixesTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private TestMfaHelper testMfaHelper;
    @Autowired private PlatformUserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AccountRepository accountRepository;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private CounterpartyRepository counterpartyRepository;
    @Autowired private TradeIngestionService tradeIngestionService;
    @Autowired private TradeRepository tradeRepository;
    @Autowired private OrderExecutionService executionService;
    @Autowired private FixOrderGateway fixOrderGateway;
    @Autowired private MakerCheckerService makerCheckerService;
    @Autowired private ReconciliationEngineService reconService;
    @Autowired private SurveillanceService surveillanceService;
    @Autowired private RiskLimitRepository riskLimitRepository;
    @Autowired private RiskManagementService riskManagementService;
    @Autowired private com.finops.platform.execution.KillSwitchService killSwitchService;

    @org.junit.jupiter.api.AfterEach
    void cleanup() {
        killSwitchService.resetKillSwitch();
    }

    private Instant t0;

    @BeforeEach
    void setup() {
        t0 = Instant.parse("2026-12-17T10:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        if (!instrumentRepository.existsById("INST-B1A")) {
            instrumentRepository.save(new Instrument("INST-B1A", "B1A", "US000000B1A1", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        }
        if (!instrumentRepository.existsById("INST-B1B")) {
            instrumentRepository.save(new Instrument("INST-B1B", "B1B", "US000000B1B1", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        }
        if (!counterpartyRepository.existsById("CP-B1")) {
            counterpartyRepository.save(new Counterparty("CP-B1", "Broker B1", "5493001KJTIIGC8Y1RB1", bt));
        }
        if (!counterpartyRepository.existsById("NASDAQ")) {
            counterpartyRepository.save(new Counterparty("NASDAQ", "NASDAQ", "5493001KJTIIGC8Y1R00", bt));
        }
        if (!counterpartyRepository.existsById("NYSE")) {
            counterpartyRepository.save(new Counterparty("NYSE", "NYSE", "5493001KJTIIGC8Y1R02", bt));
        }
        if (!accountRepository.existsById("ACC-B1-T1")) {
            accountRepository.save(new Account("ACC-B1-T1", "Batch1 T1", "USD", "TENANT-1", bt));
        }
        if (!accountRepository.existsById("ACC-B1-T2")) {
            accountRepository.save(new Account("ACC-B1-T2", "Batch1 T2", "USD", "TENANT-2", bt));
        }
        seedUser("t2_b1_maker", "OPS_MAKER,TRADER", "TENANT-2");
        seedUser("t2_b1_checker", "OPS_CHECKER", "TENANT-2");
    }

    private void seedUser(String u, String roles, String tenant) {
        if (!userRepository.existsById(u)) {
            Instant now = Instant.now();
            userRepository.save(new PlatformUser(u, passwordEncoder.encode("pass123"), roles, tenant, true, new BitemporalTimestamp(now, now)));
        }
    }

    @Test
    void f02_failsClosedWhenOpenOrdersExceedBoundOrMultiInstrumentCorrelationsMissing() {
        String acct = "ACC-B1-VAR-" + UUID.randomUUID().toString().substring(0, 6);
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        accountRepository.save(new Account(acct, "B1 VaR", "USD", "TENANT-1", bt));
        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-B1V-A-" + UUID.randomUUID(), acct, "INST-B1A", "CP-B1", Side.BUY,
                new BigDecimal("100"), new BigDecimal("100"), t0, "OMS", null), "trader1");
        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-B1V-B-" + UUID.randomUUID(), acct, "INST-B1B", "CP-B1", Side.BUY,
                new BigDecimal("100"), new BigDecimal("100"), t0, "OMS", null), "trader1");
        riskLimitRepository.save(new RiskLimit("LIM-" + acct, acct, new BigDecimal("5000000"), 1.0, new BigDecimal("100.0000"), "USD", bt));
        riskManagementService.runAndPersistVar(acct, VarMethod.PARAMETRIC, 20_000.0,
                new double[]{0.02, -0.03, 0.015, -0.025, 0.01}, 0.99, 1, null, null, "USD", "trader1");

        // Multi-instrument portfolio without per-instrument correlation series -> must FAIL CLOSED
        var noCorr = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "B1-NC-" + UUID.randomUUID(), acct, "INST-B1A", Side.SELL,
                new BigDecimal("10"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(noCorr.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(noCorr.getRejectReason()).isEqualTo("VAR_CALCULATION_UNAVAILABLE_BLOCKED");
    }

    @Test
    void f03_sameExecIdFromDifferentVenuesBooksSeparatelyToLedger() throws Exception {
        String acct = "ACC-B1-FIX-" + UUID.randomUUID().toString().substring(0, 6);
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        accountRepository.save(new Account(acct, "B1 FIX", "USD", "TENANT-1", bt));

        var ord1 = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "B1-FX1-" + UUID.randomUUID(), acct, "INST-B1A", Side.BUY,
                new BigDecimal("50"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        var ord2 = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "B1-FX2-" + UUID.randomUUID(), acct, "INST-B1A", Side.BUY,
                new BigDecimal("50"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NYSE"), "trader1");

        // Both venues use ExecID = "1"
        ExecutionReport r1 = new ExecutionReport(new OrderID(ord1.getOrderId()), new ExecID("1"),
                new ExecType(ExecType.FILL), new OrdStatus(OrdStatus.FILLED),
                new quickfix.field.Side(quickfix.field.Side.BUY), new LeavesQty(0), new CumQty(50), new AvgPx(100));
        r1.set(new ClOrdID(ord1.getClientOrderId()));
        r1.set(new LastQty(50));
        r1.set(new LastPx(100));
        fixOrderGateway.fromApp(r1, new SessionID("FIX.4.4", "FINOPS", "NASDAQ"));

        ExecutionReport r2 = new ExecutionReport(new OrderID(ord2.getOrderId()), new ExecID("1"),
                new ExecType(ExecType.FILL), new OrdStatus(OrdStatus.FILLED),
                new quickfix.field.Side(quickfix.field.Side.BUY), new LeavesQty(0), new CumQty(50), new AvgPx(100));
        r2.set(new ClOrdID(ord2.getClientOrderId()));
        r2.set(new LastQty(50));
        r2.set(new LastPx(100));
        fixOrderGateway.fromApp(r2, new SessionID("FIX.4.4", "FINOPS", "NYSE"));

        assertThat(tradeRepository.findForAccountBitemporalReplay(acct, Instant.now(), Instant.now())).hasSize(2);
    }

    @Test
    void f04_f05_tenantOwnershipEnforcedOnApprovalsExceptionsAndSurveillanceCases() throws Exception {
        // TENANT-1 approval, exception, and surveillance case
        var t1Approval = makerCheckerService.submit("CONFIG_CHANGE", "ACC-B1-T1", "t1 secret payload", "ops_maker");
        reconService.ingestConfirmation(new ExternalConfirmation(
                UUID.randomUUID().toString(), "EXT-B1-" + UUID.randomUUID(), "SW", "ACC-B1-T1", "INST-B1A", "CP-B1",
                Side.BUY, BigDecimal.TEN, BigDecimal.TEN, "USD", LocalDate.now(), LocalDate.now(), "SSI",
                new BitemporalTimestamp(t0, t0)), "ops_maker");
        reconService.runReconciliation("admin1");
        var cases = surveillanceService.runSurveillance(List.of(
                new SurveillanceDetector.OrderEvent("SW1", "ACC-B1-T1", "INST-B1A", "TR1", Side.BUY, BigDecimal.TEN, BigDecimal.TEN, "FILL", false, t0),
                new SurveillanceDetector.OrderEvent("SW2", "ACC-B1-T1", "INST-B1A", "TR1", Side.SELL, BigDecimal.TEN, BigDecimal.TEN, "FILL", false, t0.plusSeconds(5))
        ), List.of(100.0), LocalTime.NOON, 3.0, "trader1");

        // TENANT-2 user must NOT see TENANT-1 pending approvals or open exceptions
        String t2Pending = mockMvc.perform(get("/api/v1/approvals/pending").with(httpBasic("t2_b1_maker", "pass123")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(t2Pending).doesNotContain(t1Approval.getRequestId());

        String t2Excs = mockMvc.perform(get("/api/v1/reconciliation/exceptions/open").with(httpBasic("t2_b1_checker", "pass123")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(t2Excs).doesNotContain("ACC-B1-T1");

        // TENANT-2 user must get 403 when submitting/deciding TENANT-1 approval
        int t2Code = testMfaHelper.ensureEnrolledAndGetCode("t2_b1_checker");
        mockMvc.perform(post("/api/v1/approvals/" + t1Approval.getRequestId() + "/decide")
                        .with(httpBasic("t2_b1_checker", "pass123"))
                        .header("X-MFA-Code", t2Code)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approve\":true,\"reason\":\"cross-tenant\"}"))
                .andExpect(status().isForbidden());

        // TENANT-2 compliance user (if any) or single-tenant user cannot decide TENANT-1 surveillance case
        seedUser("t2_b1_comp", "COMPLIANCE_OFFICER", "TENANT-2");
        int t2CompCode = testMfaHelper.ensureEnrolledAndGetCode("t2_b1_comp");
        mockMvc.perform(post("/api/v1/surveillance/cases/" + cases.getFirst().getCaseId() + "/decide")
                        .with(httpBasic("t2_b1_comp", "pass123"))
                        .header("X-MFA-Code", t2CompCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + CaseStatus.CONFIRMED_ABUSE + "\",\"truePositive\":false,\"notes\":\"cross-tenant\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void f07_perTenantKillSwitchIsolatesTenantsAndRestrictsGlobalToAdmin() throws Exception {
        // TENANT-1 trader activates kill switch -> only TENANT-1 is halted, TENANT-2 still allowed!
        mockMvc.perform(post("/api/v1/execution/kill-switch/activate")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"T1 halt\"}"))
                .andExpect(status().isOk());

        // Single-tenant trader requesting scope=GLOBAL -> 403 Forbidden
        mockMvc.perform(post("/api/v1/execution/kill-switch/activate")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Global attempt\",\"scope\":\"GLOBAL\"}"))
                .andExpect(status().isForbidden());

        // TENANT-2 order must STILL be OPEN
        var t2Order = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "B1-T2-" + UUID.randomUUID(), "ACC-B1-T2", "INST-B1A", Side.BUY,
                BigDecimal.TEN, new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "t2_b1_maker");
        assertThat(t2Order.getState()).isEqualTo(OrderState.OPEN);
    }
}
