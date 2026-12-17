package com.finops.platform.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finops.platform.TestMfaHelper;
import com.finops.platform.TestUserBootstrap;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.execution.OrderState;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.PlatformUserRepository;
import com.finops.platform.security.TotpMfaService;
import com.finops.platform.security.UserManagementService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestUserBootstrap.class, TestMfaHelper.class})
class VarBreachEnforcementTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AccountRepository accountRepository;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private CounterpartyRepository counterpartyRepository;
    @Autowired private RiskLimitRepository riskLimitRepository;
    @Autowired private RiskManagementService riskManagementService;
    @Autowired private RiskSimulationRunRepository runRepository;
    @Autowired private RiskVarOverrideRepository overrideRepository;
    @Autowired private OrderExecutionService executionService;
    @Autowired private TradeIngestionService tradeIngestionService;
    @Autowired private UserManagementService userManagementService;
    @Autowired private TestMfaHelper testMfaHelper;
    @Autowired private PlatformUserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String accountId;

    @BeforeEach
    void setup() {
        accountId = "ACC-VAR-" + UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();
        BitemporalTimestamp bt = new BitemporalTimestamp(now, now);
        if (!instrumentRepository.existsById("INST-VAR")) {
            instrumentRepository.save(new Instrument("INST-VAR", "VAR", "US000000VAR1", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        }
        if (!instrumentRepository.existsById("INST-HEDGE")) {
            instrumentRepository.save(new Instrument("INST-HEDGE", "HDG", "US000000HDG1", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        }
        if (!counterpartyRepository.existsById("CP-VAR")) {
            counterpartyRepository.save(new Counterparty("CP-VAR", "Broker VAR", "5493001KJTIIGC8Y1RVR", bt));
        }
        accountRepository.save(new Account(accountId, "VaR Breach Test Book", "USD", "TENANT-1", bt));
        riskLimitRepository.save(new RiskLimit(
                "LIM-" + accountId, accountId, new BigDecimal("5000000"), 1.0, new BigDecimal("1000.0000"), "USD", bt));
        if (!userRepository.existsById("comp_nomfa_var")) {
            userRepository.save(new PlatformUser(
                    "comp_nomfa_var", passwordEncoder.encode("pass123"), "COMPLIANCE_OFFICER", "ALL", true, bt));
        }
    }

    @Test
    void savesBreachedRunBlocksFlipsAndHedgeRemovalCountsOpenOrdersAtomicallyAndSupportsAuthOverride() throws Exception {
        Instant t0 = Instant.parse("2026-12-16T10:00:00Z");
        // Book +100 INST-VAR @ 100 in ledger
        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-VAR-L-" + UUID.randomUUID(), accountId, "INST-VAR", "CP-VAR", Side.BUY,
                new BigDecimal("100"), new BigDecimal("100.00"), t0, "OMS", null), "trader1");

        // 1. Trigger VaR breach: still calculates, saves, and returns limitBreached=true + breachMessage
        String resp = mockMvc.perform(post("/api/v1/risk/var")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountId":"%s","method":"PARAMETRIC","portfolioValue":1000000,
                                  "historicalReturns":[0.02,-0.03,0.015,-0.025,0.01],
                                  "confidenceLevel":0.99,"horizonDays":1,"currency":"USD"
                                }
                                """.formatted(accountId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.limitBreached").value(true))
                .andExpect(jsonPath("$.breachMessage").value(org.hamcrest.Matchers.containsString("VAR_LIMIT_BREACHED")))
                .andReturn().getResponse().getContentAsString();

        String runId = objectMapper.readTree(resp).get("runId").asText();
        assertThat(runRepository.findById(runId)).isPresent();
        assertThat(runRepository.findById(runId).orElseThrow().isLimitBreached()).isTrue();

        // 2. Risk-increasing order (BUY 10) is BLOCKED
        var riskIncreasing = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-INC-" + UUID.randomUUID(), accountId, "INST-VAR", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(riskIncreasing.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(riskIncreasing.getRejectReason()).isEqualTo("VAR_BREACH_RISK_INCREASING_BLOCKED");

        // 3. Position flip (SELL 150 on +100 -> -50) is FORBIDDEN even though |-50| < |100|
        var flip = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-FLP-" + UUID.randomUUID(), accountId, "INST-VAR", Side.SELL,
                new BigDecimal("150"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(flip.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(flip.getRejectReason()).isEqualTo("VAR_BREACH_POSITION_FLIP_FORBIDDEN");

        // 4. Concurrent risk-reducing orders: two threads each try SELL 60 on +100 -> atomic open-order count allows 1, blocks 2nd!
        var pool = Executors.newFixedThreadPool(2);
        List<Callable<OrderState>> tasks = List.of(
                () -> executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                        "VAR-C1-" + UUID.randomUUID(), accountId, "INST-VAR", Side.SELL,
                        new BigDecimal("60"), new BigDecimal("100"), new BigDecimal("100"),
                        new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1").getState(),
                () -> executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                        "VAR-C2-" + UUID.randomUUID(), accountId, "INST-VAR", Side.SELL,
                        new BigDecimal("60"), new BigDecimal("100"), new BigDecimal("100"),
                        new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1").getState()
        );
        List<Future<OrderState>> futures = pool.invokeAll(tasks);
        pool.shutdown();
        List<OrderState> states = List.of(futures.get(0).get(), futures.get(1).get());
        assertThat(states).containsExactlyInAnyOrder(OrderState.OPEN, OrderState.REJECTED);

        // 5. Portfolio-level hedge removal: re-run VaR with correlated per-instrument returns, add -40 INST-HEDGE @ 100 (net=0).
        // Buying 20 INST-HEDGE removes hedge (|net| and correlated VaR increase) -> BLOCKED!
        double[] instRet = new double[]{0.02, -0.03, 0.015, -0.025, 0.01};
        riskManagementService.runAndPersistVar(accountId, VarMethod.MONTE_CARLO, 1_000_000.0, instRet,
                java.util.Map.of("INST-VAR", instRet, "INST-HEDGE", instRet),
                0.99, 1, 42L, 1000, "USD", "trader1");
        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-VAR-H-" + UUID.randomUUID(), accountId, "INST-HEDGE", "CP-VAR", Side.SELL,
                new BigDecimal("40"), new BigDecimal("100.00"), t0.plusSeconds(5), "OMS", null), "trader1");
        var hedgeRemoval = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-HDG-" + UUID.randomUUID(), accountId, "INST-HEDGE", Side.BUY,
                new BigDecimal("20"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(hedgeRemoval.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(hedgeRemoval.getRejectReason()).isEqualTo("VAR_BREACH_PROJECTED_VAR_INCREASED");

        // 6. Authenticated override workflow: requester=trader1, approver=compliance1 (with MFA)
        String reqResp = mockMvc.perform(post("/api/v1/risk/overrides/request")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"%s\",\"reason\":\"Desk hedge\",\"durationMinutes\":15}".formatted(accountId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.maker").value("trader1"))
                .andReturn().getResponse().getContentAsString();
        String reqId = objectMapper.readTree(reqResp).get("requestId").asText();

        // Unenrolled approver -> 403 Forbidden
        mockMvc.perform(post("/api/v1/risk/overrides/" + reqId + "/approve")
                        .with(httpBasic("comp_nomfa_var", "pass123")))
                .andExpect(status().isForbidden());

        // Same user (trader1) trying to approve own request -> 403 Forbidden
        mockMvc.perform(post("/api/v1/risk/overrides/" + reqId + "/approve")
                        .with(httpBasic("trader1", "change-me-trader")))
                .andExpect(status().isForbidden());

        // Authorized approver (compliance1) with valid MFA -> 200 OK
        int compCode = testMfaHelper.ensureEnrolledAndGetCode("compliance1");
        mockMvc.perform(post("/api/v1/risk/overrides/" + reqId + "/approve")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .header("X-MFA-Code", compCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checker").value("compliance1"));

        var underOverride = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-OVR-" + UUID.randomUUID(), accountId, "INST-VAR", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(underOverride.getState()).isEqualTo(OrderState.OPEN);

        // 7. Expired override -> risk-increasing order is BLOCKED again
        overrideRepository.deleteAll();
        overrideRepository.save(new RiskVarOverride(
                UUID.randomUUID().toString(), accountId, "trader1", "compliance1", "Expired",
                Instant.now().minusSeconds(60), new BitemporalTimestamp(Instant.now().minusSeconds(120), Instant.now().minusSeconds(120))));
        var afterExpiry = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-EXP-" + UUID.randomUUID(), accountId, "INST-VAR", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(afterExpiry.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(afterExpiry.getRejectReason()).isEqualTo("VAR_BREACH_RISK_INCREASING_BLOCKED");

        // 8. Clear breach with a low-VaR run (<= 1000) -> risk-increasing order ALLOWED
        mockMvc.perform(post("/api/v1/risk/var")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountId":"%s","method":"PARAMETRIC","portfolioValue":1000,
                                  "historicalReturns":[0.001,-0.001,0.001,-0.001],
                                  "confidenceLevel":0.99,"horizonDays":1,"currency":"USD"
                                }
                                """.formatted(accountId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.limitBreached").value(false));

        var afterClear = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-CLR-" + UUID.randomUUID(), accountId, "INST-VAR", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(afterClear.getState()).isEqualTo(OrderState.OPEN);
    }

    @Test
    void failsClosedWhenVarCannotBeCalculatedDuringBreach() {
        String acctNoReturns = "ACC-NOVAR-" + UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();
        BitemporalTimestamp bt = new BitemporalTimestamp(now, now);
        accountRepository.save(new Account(acctNoReturns, "Missing Returns Book", "USD", "TENANT-1", bt));
        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-NOVAR-" + UUID.randomUUID(), acctNoReturns, "INST-VAR", "CP-VAR", Side.BUY,
                new BigDecimal("100"), new BigDecimal("100.00"), now, "OMS", null), "trader1");

        // Persist a breached run WITHOUT model inputs (simulating missing/corrupt VaR inputs)
        RiskSimulationRun brokenRun = new RiskSimulationRun(
                UUID.randomUUID().toString(), acctNoReturns, VarMethod.PARAMETRIC, 0.99, 1, null, null,
                "hash", "RISK_VAR_V1", new BigDecimal("5000.0000"), new BigDecimal("6000.0000"), "USD", bt);
        brokenRun.markLimitBreached("VAR_LIMIT_BREACHED: 5000 > 1000");
        runRepository.save(brokenRun);

        // Even a normally risk-reducing SELL fails closed when projected VaR cannot be calculated
        var blocked = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-FAILCLOSED-" + UUID.randomUUID(), acctNoReturns, "INST-VAR", Side.SELL,
                new BigDecimal("20"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), null, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(blocked.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(blocked.getRejectReason()).isEqualTo("VAR_CALCULATION_UNAVAILABLE_BLOCKED");
    }
}
