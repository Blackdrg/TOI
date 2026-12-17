package com.finops.platform.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finops.platform.TestUserBootstrap;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.execution.OrderState;
import com.finops.platform.ledger.Side;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.PlatformUserRepository;
import com.finops.platform.security.TotpMfaService;
import com.finops.platform.security.UserManagementService;
import java.math.BigDecimal;
import java.time.Instant;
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
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class VarBreachEnforcementTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AccountRepository accountRepository;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private RiskLimitRepository riskLimitRepository;
    @Autowired private RiskSimulationRunRepository runRepository;
    @Autowired private RiskVarOverrideRepository overrideRepository;
    @Autowired private OrderExecutionService executionService;
    @Autowired private UserManagementService userManagementService;
    @Autowired private TotpMfaService mfaService;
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
        accountRepository.save(new Account(accountId, "VaR Breach Test Book", "USD", "TENANT-1", bt));
        riskLimitRepository.save(new RiskLimit(
                "LIM-" + accountId, accountId, new BigDecimal("5000000"), 1.0, new BigDecimal("1000.0000"), "USD", bt));
        if (!userRepository.existsById("comp_nomfa_var")) {
            userRepository.save(new PlatformUser(
                    "comp_nomfa_var", passwordEncoder.encode("pass123"), "COMPLIANCE_OFFICER", "ALL", true, bt));
        }
    }

    @Test
    void savesBreachedRunReturnsFlagBlocksRiskIncreasingAllowsRiskReducingAndSupportsMfaOverrideAndClear() throws Exception {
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

        // 2. Risk-increasing order (BUY 10 when position is +100) is BLOCKED
        var riskIncreasing = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-INC-" + UUID.randomUUID(), accountId, "INST-VAR", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), new BigDecimal("100"), ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(riskIncreasing.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(riskIncreasing.getRejectReason()).isEqualTo("VAR_BREACH_RISK_INCREASING_BLOCKED");

        // 3. Risk-reducing order (SELL 40 when position is +100 -> +60) is ALLOWED
        var riskReducing = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-RED-" + UUID.randomUUID(), accountId, "INST-VAR", Side.SELL,
                new BigDecimal("40"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), new BigDecimal("100"), ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(riskReducing.getState()).isEqualTo(OrderState.OPEN);

        // 4. Override without MFA or by unenrolled user -> 403 Forbidden
        mockMvc.perform(post("/api/v1/risk/overrides")
                        .with(httpBasic("comp_nomfa_var", "pass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"%s\",\"requestedBy\":\"trader1\",\"reason\":\"Hedge\",\"durationMinutes\":15}"
                                .formatted(accountId)))
                .andExpect(status().isForbidden());

        // 5. Same-user requester == approver -> 400 Bad Request
        String compSecret = userManagementService.enrollMfa("compliance1", "admin1");
        int compCode = mfaService.generateCodeForStep(compSecret, Instant.now().getEpochSecond() / 30);
        mockMvc.perform(post("/api/v1/risk/overrides")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .header("X-MFA-Code", compCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"%s\",\"requestedBy\":\"compliance1\",\"reason\":\"Self\",\"durationMinutes\":15}"
                                .formatted(accountId)))
                .andExpect(status().isBadRequest());

        // 6. Authorized user (compliance1 != trader1) with valid MFA approves time-limited override -> 201 Created
        mockMvc.perform(post("/api/v1/risk/overrides")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .header("X-MFA-Code", compCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"%s\",\"requestedBy\":\"trader1\",\"reason\":\"Desk hedge\",\"durationMinutes\":15}"
                                .formatted(accountId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.approvedBy").value("compliance1"));

        // Risk-increasing order is now ALLOWED under active override
        var underOverride = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-OVR-" + UUID.randomUUID(), accountId, "INST-VAR", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), new BigDecimal("100"), ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(underOverride.getState()).isEqualTo(OrderState.OPEN);

        // 7. Expired override -> risk-increasing order is BLOCKED again
        overrideRepository.deleteAll();
        overrideRepository.save(new RiskVarOverride(
                UUID.randomUUID().toString(), accountId, "trader1", "compliance1", "Expired",
                Instant.now().minusSeconds(60), new BitemporalTimestamp(Instant.now().minusSeconds(120), Instant.now().minusSeconds(120))));
        var afterExpiry = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "VAR-EXP-" + UUID.randomUUID(), accountId, "INST-VAR", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), new BigDecimal("100"), ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(afterExpiry.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(afterExpiry.getRejectReason()).isEqualTo("VAR_BREACH_RISK_INCREASING_BLOCKED");

        // 8. Clear breach with a low-VaR run (<= 1000) -> limitBreached=false -> risk-increasing order ALLOWED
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
                new BigDecimal("100"), new BigDecimal("100"), ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(afterClear.getState()).isEqualTo(OrderState.OPEN);
    }
}
