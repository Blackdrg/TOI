package com.finops.platform.surveillance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.context.annotation.Import({com.finops.platform.TestUserBootstrap.class, com.finops.platform.TestMfaHelper.class})
class Phase5SurveillanceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private com.finops.platform.security.UserManagementService userManagementService;

    @Autowired
    private com.finops.platform.TestMfaHelper testMfaHelper;

    @Autowired
    private com.finops.platform.referencedata.AccountRepository accountRepository;

    @Test
    void versionsRulesDetectsWashTradeManagesCaseAndProducesRegulatoryReport() throws Exception {
        if (!accountRepository.existsById("ACC-1")) {
            Instant now = Instant.now();
            accountRepository.save(new com.finops.platform.referencedata.Account(
                    "ACC-1", "Default Book", "USD", "TENANT-1",
                    new com.finops.platform.common.BitemporalTimestamp(now, now)));
        }
        // 1. Create and approve a versioned rule (maker != checker)
        String ruleResp = mockMvc.perform(post("/api/v1/surveillance/rules")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ruleType": "WASH_TRADE",
                                  "versionNumber": 1,
                                  "thresholdJson": "{\\"windowSeconds\\":60}"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();

        String ruleVersionId = objectMapper.readTree(ruleResp).get("ruleVersionId").asText();

        int adminCode = testMfaHelper.ensureEnrolledAndGetCode("admin1");

        mockMvc.perform(post("/api/v1/surveillance/rules/" + ruleVersionId + "/approve")
                        .with(httpBasic("admin1", "change-me-admin"))
                        .header("X-MFA-Code", adminCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // 2. Scan order stream containing a wash trade
        Instant scanStart = Instant.now().minusSeconds(60);
        String scanResp = mockMvc.perform(post("/api/v1/surveillance/scan")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "events": [
                                    {"orderId":"W1","accountId":"ACC-1","instrumentId":"AAPL","traderId":"TR1","side":"BUY","quantity":100,"price":195.0,"eventType":"FILL","isClientOrder":false,"eventTime":"2026-12-16T15:00:00Z"},
                                    {"orderId":"W2","accountId":"ACC-1","instrumentId":"AAPL","traderId":"TR1","side":"SELL","quantity":100,"price":195.0,"eventType":"FILL","isClientOrder":false,"eventTime":"2026-12-16T15:00:15Z"}
                                  ],
                                  "historicalVolumes": [100.0, 105.0, 98.0],
                                  "marketCloseUtc": "21:00:00",
                                  "unusualVolumeZThreshold": 3.0
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alertType").value("WASH_TRADE"))
                .andExpect(jsonPath("$[0].ruleVersionId").value(ruleVersionId))
                .andReturn().getResponse().getContentAsString();

        JsonNode cases = objectMapper.readTree(scanResp);
        assertThat(cases).hasSize(1);
        String caseId = cases.get(0).get("caseId").asText();

        // 3. Compliance officer decides case as CONFIRMED_ABUSE (truePositive=true)
        int complianceCode = testMfaHelper.ensureEnrolledAndGetCode("compliance1");
        mockMvc.perform(post("/api/v1/surveillance/cases/" + caseId + "/decide")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .header("X-MFA-Code", complianceCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED_ABUSE\",\"truePositive\":true,\"notes\":\"Confirmed self-cross\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED_ABUSE"));

        // 4. Verify precision & recall metrics and regulatory report
        mockMvc.perform(get("/api/v1/surveillance/metrics")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .param("totalRealCases", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precision").value(1.0))
                .andExpect(jsonPath("$.recall").value(1.0));

        mockMvc.perform(get("/api/v1/surveillance/reports")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .param("jurisdiction", "SEC_FINRA")
                        .param("from", scanStart.toString())
                        .param("to", Instant.now().plusSeconds(60).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reportableCaseCount").value(1));
    }
}
