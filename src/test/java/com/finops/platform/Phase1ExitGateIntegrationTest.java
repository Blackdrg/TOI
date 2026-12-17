package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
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
@org.springframework.context.annotation.Import(TestUserBootstrap.class)
class Phase1ExitGateIntegrationTest {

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
    private com.finops.platform.security.UserManagementService userManagementService;

    @Autowired
    private com.finops.platform.security.TotpMfaService mfaService;

    @BeforeEach
    void seedReferenceData() {
        Instant seedTime = Instant.parse("2026-12-01T00:00:00Z");
        BitemporalTimestamp ts = new BitemporalTimestamp(seedTime, seedTime);

        if (!instrumentRepository.existsById("INST-AAPL")) {
            instrumentRepository.save(new Instrument(
                    "INST-AAPL", "AAPL", "US0378331005", "CASH_EQUITY", "USD", "US_CASH_EQUITY", ts));
        }
        if (!accountRepository.existsById("ACC-PROP-1")) {
            accountRepository.save(new Account("ACC-PROP-1", "Prop Equities Book", "USD", "TENANT-1", ts));
        }
        if (!counterpartyRepository.existsById("CP-BROKER-1")) {
            counterpartyRepository.save(new Counterparty("CP-BROKER-1", "Prime Broker A", "5493001KJTIIGC8Y1R12", ts));
        }
    }

    @Test
    void tradeEntersIsStoredReplayedAndAuditedEndToEnd() throws Exception {
        String trade1Payload = """
                {
                  "tradeId": "TRD-EXIT-001",
                  "accountId": "ACC-PROP-1",
                  "instrumentId": "INST-AAPL",
                  "counterpartyId": "CP-BROKER-1",
                  "side": "BUY",
                  "quantity": 100,
                  "price": 195.25,
                  "eventTime": "2026-12-16T14:30:00Z",
                  "sourceSystem": "OMS_FIX"
                }
                """;

        mockMvc.perform(post("/api/v1/trades")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(trade1Payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tradeId").value("TRD-EXIT-001"))
                .andExpect(jsonPath("$.notional").value(19525.00))
                .andExpect(jsonPath("$.settlementDate").value("2026-12-17"));

        Instant afterTrade1Recorded = Instant.now();

        String trade2Payload = """
                {
                  "tradeId": "TRD-EXIT-002",
                  "accountId": "ACC-PROP-1",
                  "instrumentId": "INST-AAPL",
                  "counterpartyId": "CP-BROKER-1",
                  "side": "SELL",
                  "quantity": 40,
                  "price": 196.00,
                  "eventTime": "2026-12-16T15:00:00Z",
                  "sourceSystem": "OMS_FIX"
                }
                """;

        mockMvc.perform(post("/api/v1/trades")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(trade2Payload))
                .andExpect(status().isCreated());

        Instant afterTrade2Recorded = Instant.now();

        // Bitemporal replay as of Trade 1: netQuantity == 100
        mockMvc.perform(get("/api/v1/positions/replay")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .param("accountId", "ACC-PROP-1")
                        .param("asOfEventTime", "2026-12-16T14:30:00Z")
                        .param("asOfRecordedTime", afterTrade1Recorded.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].netQuantity").value(100));

        // Bitemporal replay as of Trade 2: netQuantity == 60
        mockMvc.perform(get("/api/v1/positions/replay")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .param("accountId", "ACC-PROP-1")
                        .param("asOfEventTime", "2026-12-16T15:00:00Z")
                        .param("asOfRecordedTime", afterTrade2Recorded.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].netQuantity").value(60));

        // Maker-checker four-eyes enforcement
        String approvalSubmit = """
                {
                  "requestType": "TRADE_CANCEL",
                  "entityId": "TRD-EXIT-002",
                  "payload": "Duplicate booking from OMS"
                }
                """;
        String submitResponse = mockMvc.perform(post("/api/v1/approvals")
                        .with(httpBasic("ops_maker", "change-me-maker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(approvalSubmit))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode submitJson = objectMapper.readTree(submitResponse);
        String requestId = submitJson.get("requestId").asText();

        // Same user (ops_maker) cannot approve (even if they had role; here role check also blocks)
        mockMvc.perform(post("/api/v1/approvals/" + requestId + "/decide")
                        .with(httpBasic("ops_maker", "change-me-maker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approve\":true,\"reason\":\"Self approve\"}"))
                .andExpect(status().isForbidden());

        // Different user with OPS_CHECKER role approves (with MFA)
        String checkerSecret = userManagementService.enrollMfa("ops_checker", "admin1");
        int checkerCode = mfaService.generateCodeForStep(checkerSecret, Instant.now().getEpochSecond() / 30);
        mockMvc.perform(post("/api/v1/approvals/" + requestId + "/decide")
                        .with(httpBasic("ops_checker", "change-me-checker"))
                        .header("X-MFA-Code", checkerCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approve\":true,\"reason\":\"Verified against broker confirm\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Tamper-evident audit chain verification
        String verifyResponse = mockMvc.perform(get("/api/v1/audit/verify")
                        .with(httpBasic("compliance1", "change-me-compliance")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode verifyJson = objectMapper.readTree(verifyResponse);
        assertThat(verifyJson.get("totalEvents").asInt()).isGreaterThanOrEqualTo(4);
    }
}
