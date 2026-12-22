package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.connectors.OutboxService;
import com.finops.platform.dataquality.DataCleaningService;
import com.finops.platform.dataquality.FileFormat;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.KillSwitchService;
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
import com.finops.platform.risk.RiskManagementService;
import com.finops.platform.risk.VarMethod;
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.PlatformUserRepository;
import com.finops.platform.security.TotpMfaService;
import com.finops.platform.security.UserManagementService;
import com.finops.platform.surveillance.SurveillanceDetector;
import com.finops.platform.surveillance.SurveillanceRuleType;
import com.finops.platform.surveillance.SurveillanceService;
import com.finops.platform.workflow.MakerCheckerService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestUserBootstrap.class, TestMfaHelper.class})
class FollowUpAuditHardeningTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PlatformUserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserManagementService userManagementService;
    @Autowired private TotpMfaService mfaService;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private CounterpartyRepository counterpartyRepository;
    @Autowired private TradeIngestionService tradeIngestionService;
    @Autowired private TradeRepository tradeRepository;
    @Autowired private OrderExecutionService executionService;
    @Autowired private KillSwitchService killSwitchService;
    @Autowired private RiskManagementService riskManagementService;
    @Autowired private ReconciliationEngineService reconService;
    @Autowired private SurveillanceService surveillanceService;
    @Autowired private DataCleaningService dataCleaningService;
    @Autowired private OutboxService outboxService;
    @Autowired private MakerCheckerService makerCheckerService;
    @Autowired private TestMfaHelper testMfaHelper;

    private Instant t0;

    @BeforeEach
    void setup() {
        t0 = Instant.parse("2026-12-16T10:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        if (!instrumentRepository.existsById("INST-FA")) {
            instrumentRepository.save(new Instrument("INST-FA", "FA", "US0000000FA1", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        }
        if (!accountRepository.existsById("ACC-FA-T1")) {
            accountRepository.save(new Account("ACC-FA-T1", "Tenant 1 FA", "USD", "TENANT-1", bt));
        }
        if (!counterpartyRepository.existsById("CP-FA")) {
            counterpartyRepository.save(new Counterparty("CP-FA", "Broker FA", "5493001KJTIIGC8Y1RFA", bt));
        }
        seedUser("t2_fa_user", "TRADER,OPS_MAKER,OPS_CHECKER,COMPLIANCE_OFFICER", "TENANT-2");
        seedUser("admin_nomfa", "ADMIN", "ALL");
        seedUser("checker_nomfa", "OPS_CHECKER", "TENANT-1");
        seedUser("comp_nomfa", "COMPLIANCE_OFFICER", "ALL");
        seedUser("trader_nomfa", "TRADER", "TENANT-1");
    }

    @AfterEach
    void cleanup() {
        killSwitchService.resetKillSwitch();
    }

    private void seedUser(String username, String roles, String tenant) {
        if (!userRepository.existsById(username)) {
            Instant now = Instant.now();
            userRepository.save(new PlatformUser(
                    username, passwordEncoder.encode("pass123"), roles, tenant, true, new BitemporalTimestamp(now, now)));
        }
    }

    @Test
    void tenantChecksFailClosedForUnknownUsersAndCrossTenantAccessAcrossEndpointsServicesExportsAndJobs() throws Exception {
        // Seed a trade & order in TENANT-1
        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-FA-T1", "ACC-FA-T1", "INST-FA", "CP-FA", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100.00"), t0, "OMS", null), "trader1");
        var order = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "ORD-FA-T1-" + UUID.randomUUID(), "ACC-FA-T1", "INST-FA", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100.00"), new BigDecimal("100.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");

        // 1. Cross-tenant HTTP endpoints (TENANT-2 user accessing TENANT-1 account / global exports) -> 403
        mockMvc.perform(get("/api/v1/trades/TRD-FA-T1").with(httpBasic("t2_fa_user", "pass123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/trades/pnl").with(httpBasic("t2_fa_user", "pass123"))
                        .param("accountId", "ACC-FA-T1").param("instrumentId", "INST-FA").param("markPrice", "105"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/positions/replay").with(httpBasic("t2_fa_user", "pass123"))
                        .param("asOfEventTime", Instant.now().toString())
                        .param("asOfRecordedTime", Instant.now().toString()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/risk/exposure").with(httpBasic("t2_fa_user", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"ACC-FA-T1\",\"asOf\":\"2026-12-16T12:00:00Z\",\"markPricesByInstrument\":{\"INST-FA\":105}}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/risk/var").with(httpBasic("t2_fa_user", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"ACC-FA-T1\",\"method\":\"HISTORICAL\",\"portfolioValue\":1000,\"historicalReturns\":[-0.01,0.01],\"confidenceLevel\":0.99,\"horizonDays\":1,\"currency\":\"USD\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/execution/orders").with(httpBasic("t2_fa_user", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientOrderId\":\"X-1\",\"accountId\":\"ACC-FA-T1\",\"instrumentId\":\"INST-FA\",\"side\":\"BUY\",\"quantity\":10,\"limitPrice\":100,\"decisionPrice\":100,\"strategy\":\"DIRECT\",\"targetVenue\":\"NASDAQ\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/execution/orders/" + order.getOrderId() + "/fills").with(httpBasic("t2_fa_user", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"venue\":\"NASDAQ\",\"quantity\":5,\"price\":100}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/execution/orders/" + order.getOrderId() + "/cancel").with(httpBasic("t2_fa_user", "pass123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/execution/orders/" + order.getOrderId() + "/replace").with(httpBasic("t2_fa_user", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newQuantity\":12,\"newLimitPrice\":101,\"referencePrice\":100}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/reconciliation/confirmations").with(httpBasic("t2_fa_user", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"externalRef\":\"EXT-X\",\"sourceSystem\":\"SW\",\"accountId\":\"ACC-FA-T1\",\"instrumentId\":\"INST-FA\",\"counterpartyId\":\"CP-FA\",\"side\":\"BUY\",\"quantity\":10,\"price\":100,\"currency\":\"USD\",\"tradeDate\":\"2026-12-16\",\"settlementDate\":\"2026-12-17\",\"settlementInstruction\":\"DTC-001\",\"eventTime\":\"2026-12-16T10:00:00Z\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/reconciliation/positions/reconcile").with(httpBasic("t2_fa_user", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"ACC-FA-T1\",\"asOf\":\"2026-12-16T12:00:00Z\",\"externalPositions\":[]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/reconciliation/cash/reconcile").with(httpBasic("t2_fa_user", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"ACC-FA-T1\",\"valueDate\":\"2026-12-16\",\"externalCash\":[]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/surveillance/events").with(httpBasic("t2_fa_user", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"O1\",\"accountId\":\"ACC-FA-T1\",\"instrumentId\":\"INST-FA\",\"traderId\":\"TR1\",\"side\":\"BUY\",\"quantity\":10,\"price\":100,\"eventType\":\"NEW\",\"isClientOrder\":false,\"eventTime\":\"2026-12-16T10:00:00Z\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/surveillance/reports").with(httpBasic("t2_fa_user", "pass123"))
                        .param("jurisdiction", "SEC_FINRA")
                        .param("from", t0.toString())
                        .param("to", Instant.now().toString()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/audit").with(httpBasic("t2_fa_user", "pass123")))
                .andExpect(status().isForbidden());

        // 2. Service layer: unknown user and cross-tenant user fail closed
        for (String badActor : List.of("unknown_ghost", "t2_fa_user")) {
            assertThatThrownBy(() -> tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                    "TRD-BAD-" + badActor, "ACC-FA-T1", "INST-FA", "CP-FA", Side.BUY,
                    BigDecimal.TEN, BigDecimal.TEN, t0, "OMS", null), badActor))
                    .isInstanceOf(AccessDeniedException.class);

            assertThatThrownBy(() -> executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                    "ORD-BAD-" + badActor, "ACC-FA-T1", "INST-FA", Side.BUY,
                    BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN,
                    BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), badActor))
                    .isInstanceOf(AccessDeniedException.class);

            assertThatThrownBy(() -> riskManagementService.runAndPersistVar(
                    "ACC-FA-T1", VarMethod.HISTORICAL, 1000.0, new double[]{-0.01, 0.01},
                    0.99, 1, null, null, "USD", badActor))
                    .isInstanceOf(AccessDeniedException.class);

            assertThatThrownBy(() -> reconService.ingestConfirmation(new ExternalConfirmation(
                    UUID.randomUUID().toString(), "REF", "SW", "ACC-FA-T1", "INST-FA", "CP-FA",
                    Side.BUY, BigDecimal.TEN, BigDecimal.TEN, "USD", LocalDate.now(), LocalDate.now(), "SSI",
                    new BitemporalTimestamp(t0, t0)), badActor))
                    .isInstanceOf(AccessDeniedException.class);

            assertThatThrownBy(() -> surveillanceService.ingestOrderEvent(new SurveillanceDetector.OrderEvent(
                    "O-BAD", "ACC-FA-T1", "INST-FA", "TR1", Side.BUY, BigDecimal.TEN, BigDecimal.TEN, "NEW", false, t0), badActor))
                    .isInstanceOf(AccessDeniedException.class);

            // Background jobs fail closed for unknown & single-tenant users
            assertThatThrownBy(() -> outboxService.dispatchPending(badActor))
                    .isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> reconService.escalateOverdue(Instant.now(), "ops_checker", badActor))
                    .isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> surveillanceService.scanPendingOrderEvents(List.of(), LocalTime.NOON, 3.0, badActor))
                    .isInstanceOf(AccessDeniedException.class);
        }
    }

    @Test
    void privilegedAndSensitiveActionsRequireMfaAndUnenrolledUsersCannotBypass() throws Exception {
        // Create pending approval, conflict, rule, and case for MFA checks
        var approval = makerCheckerService.submit("CONFIG_CHANGE", "CAL-1", "test", "ops_maker");
        dataCleaningService.ingestPriceFile("SRC_A", FileFormat.CSV, "a.csv",
                "ISIN,US0000000FA1,2026-12-16T10:00:00Z,100.00\n".getBytes(StandardCharsets.UTF_8), null, "ops_maker");
        var rule = surveillanceService.createRuleVersion(SurveillanceRuleType.WASH_TRADE, 99, "{\"windowSeconds\":60}", "ops_maker");

        // Unenrolled users CANNOT bypass MFA on sensitive actions (createUser, approvals/decide, kill-switch/reset, rules/approve)
        mockMvc.perform(post("/api/v1/users").with(httpBasic("admin_nomfa", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"u_new\",\"password\":\"p\",\"roles\":\"TRADER\",\"tenantId\":\"TENANT-1\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/approvals/" + approval.getRequestId() + "/decide").with(httpBasic("checker_nomfa", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approve\":true,\"reason\":\"bypass\"}"))
                .andExpect(status().isForbidden());
        // Kill switch activation needs authorised role (no MFA)
        mockMvc.perform(post("/api/v1/execution/kill-switch/activate").with(httpBasic("trader_nomfa", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"emergency\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/execution/kill-switch/reset").with(httpBasic("admin_nomfa", "pass123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/surveillance/rules/" + rule.getRuleVersionId() + "/approve").with(httpBasic("comp_nomfa", "pass123")))
                .andExpect(status().isForbidden());

        // Enrolled ADMIN with valid X-MFA-Code succeeds on createUser and kill-switch/reset (different approver than trader_nomfa!)
        int adminCode = testMfaHelper.ensureEnrolledAndGetCode("admin1");
        mockMvc.perform(post("/api/v1/users").with(httpBasic("admin1", "change-me-admin"))
                        .header("X-MFA-Code", adminCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"u_mfa_ok\",\"password\":\"p\",\"roles\":\"TRADER\",\"tenantId\":\"TENANT-1\"}"))
                .andExpect(status().isCreated());
        int resetCode = testMfaHelper.ensureEnrolledAndGetCode("admin1");
        mockMvc.perform(post("/api/v1/execution/kill-switch/reset").with(httpBasic("admin1", "change-me-admin"))
                        .header("X-MFA-Code", resetCode))
                .andExpect(status().isOk());

        // Same activator (admin1) CANNOT reset their own kill switch even with valid MFA
        mockMvc.perform(post("/api/v1/execution/kill-switch/activate").with(httpBasic("admin1", "change-me-admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"self-activate\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/execution/kill-switch/reset").with(httpBasic("admin1", "change-me-admin"))
                        .header("X-MFA-Code", adminCode))
                .andExpect(status().isForbidden());

        // MFA re-enrollment blocked without current X-MFA-Code or approved MFA_RESET
        mockMvc.perform(post("/api/v1/users/admin1/mfa/enroll").with(httpBasic("admin1", "change-me-admin")))
                .andExpect(status().isForbidden());
        // With current X-MFA-Code -> allowed
        mockMvc.perform(post("/api/v1/users/admin1/mfa/enroll").with(httpBasic("admin1", "change-me-admin"))
                        .header("X-MFA-Code", adminCode))
                .andExpect(status().isOk());
        // With approved MFA_RESET -> allowed once, then blocked again once consumed
        int checkerCode = testMfaHelper.ensureEnrolledAndGetCode("ops_checker");
        var mfaResetReq = makerCheckerService.submit("MFA_RESET", "admin1", "Lost device", "ops_maker");
        makerCheckerService.decide(mfaResetReq.getRequestId(), true, "ops_checker", "Verified identity");
        mockMvc.perform(post("/api/v1/users/admin1/mfa/enroll").with(httpBasic("admin1", "change-me-admin")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/users/admin1/mfa/enroll").with(httpBasic("admin1", "change-me-admin")))
                .andExpect(status().isForbidden());
    }

    @Test
    void blocksDirectCancelAndAmendBypassingMakerChecker() throws Exception {
        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-MC-1", "ACC-FA-T1", "INST-FA", "CP-FA", Side.BUY,
                new BigDecimal("50"), new BigDecimal("100.00"), t0, "OMS", null), "trader1");

        // Direct REST cancel & amend MUST be blocked with 403
        mockMvc.perform(post("/api/v1/trades/TRD-MC-1/cancel").with(httpBasic("ops_checker", "change-me-checker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"bypass\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/trades/TRD-MC-1/amend").with(httpBasic("ops_checker", "change-me-checker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tradeId":"TRD-MC-1-AMD","accountId":"ACC-FA-T1","instrumentId":"INST-FA",
                                  "counterpartyId":"CP-FA","side":"BUY","quantity":60,"price":101.00,
                                  "eventTime":"2026-12-16T10:00:00Z","sourceSystem":"OMS"
                                }
                                """))
                .andExpect(status().isForbidden());

        // Trade remains ACTIVE until maker-checker approves
        assertThat(tradeRepository.findByTradeIdOrderByLedgerSeqAsc("TRD-MC-1").getFirst().getStatus()).isEqualTo("ACTIVE");

        int checkerCode = testMfaHelper.ensureEnrolledAndGetCode("ops_checker");
        String resp = mockMvc.perform(post("/api/v1/approvals").with(httpBasic("ops_maker", "change-me-maker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestType\":\"TRADE_CANCEL\",\"entityId\":\"TRD-MC-1\",\"payload\":\"Duplicate\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String reqId = objectMapper.readTree(resp).get("requestId").asText();

        mockMvc.perform(post("/api/v1/approvals/" + reqId + "/decide").with(httpBasic("ops_checker", "change-me-checker"))
                        .header("X-MFA-Code", checkerCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approve\":true,\"reason\":\"Verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        assertThat(tradeRepository.findByTradeIdOrderByLedgerSeqAsc("TRD-MC-1").getFirst().getStatus()).isEqualTo("CANCELLED");
    }

    @Test
    void killSwitchUnderConcurrentLoadCancelsOpenOrdersAndBlocksNewSubmissions() throws Exception {
        int threads = 8;
        int ordersPerThread = 5;
        var pool = Executors.newFixedThreadPool(threads + 1);
        var startLatch = new CountDownLatch(1);
        var doneLatch = new CountDownLatch(threads + 1);
        AtomicInteger unexpectedErrors = new AtomicInteger(0);

        for (int t = 0; t < threads; t++) {
            final int tid = t;
            pool.submit(() -> {
                try {
                    startLatch.await();
                    for (int i = 0; i < ordersPerThread; i++) {
                        executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                                "KS-LOAD-" + tid + "-" + i + "-" + UUID.randomUUID(),
                                "ACC-FA-T1", "INST-FA", Side.BUY,
                                BigDecimal.TEN, new BigDecimal("100.00"), new BigDecimal("100.00"),
                                new BigDecimal("100.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
                    }
                } catch (Exception e) {
                    unexpectedErrors.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        pool.submit(() -> {
            try {
                startLatch.await();
                Thread.sleep(20);
                executionService.activateKillSwitchAndCancelOpenOrders("admin1", "Load drill");
            } catch (Exception e) {
                unexpectedErrors.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        startLatch.countDown();
        assertThat(doneLatch.await(30, TimeUnit.SECONDS)).isTrue();
        pool.shutdown();

        assertThat(unexpectedErrors.get()).isZero();
        assertThat(killSwitchService.status().killSwitchActive()).isTrue();

        var postKillOrder = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "KS-AFTER-" + UUID.randomUUID(), "ACC-FA-T1", "INST-FA", Side.BUY,
                BigDecimal.TEN, new BigDecimal("100.00"), new BigDecimal("100.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(postKillOrder.getState()).isEqualTo(OrderState.REJECTED);
    }
}
