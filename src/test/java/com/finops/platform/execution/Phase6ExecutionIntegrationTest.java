package com.finops.platform.execution;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.ObjectMapper;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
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
@org.springframework.context.annotation.Import({com.finops.platform.TestUserBootstrap.class, com.finops.platform.TestMfaHelper.class})
class Phase6ExecutionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private KillSwitchService killSwitchService;

    @Autowired
    private InstrumentRepository instrumentRepository;

    @Autowired
    private com.finops.platform.security.UserManagementService userManagementService;

    @Autowired
    private com.finops.platform.TestMfaHelper testMfaHelper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @BeforeEach
    void seedRefData() {
        Instant ts = Instant.parse("2026-12-01T00:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(ts, ts);
        if (!instrumentRepository.existsById("INST-AAPL")) {
            instrumentRepository.save(new Instrument("INST-AAPL", "AAPL", "US0378331005", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        }
        if (!accountRepository.existsById("ACC-1")) {
            accountRepository.save(new Account("ACC-1", "Execution Book 1", "USD", "TENANT-1", bt));
        }
        if (!counterpartyRepository.existsById("NASDAQ")) {
            counterpartyRepository.save(new Counterparty("NASDAQ", "NASDAQ Exchange", "5493001KJTIIGC8Y1R00", bt));
        }
    }

    @AfterEach
    void resetKillSwitch() {
        killSwitchService.resetKillSwitch();
    }

    @Test
    void enforcesPreTradeControlsMeasuresShortfallAndTestsKillSwitch() throws Exception {
        // 1. Price band violation (>5% away from referencePrice 100.00) -> REJECTED
        mockMvc.perform(post("/api/v1/execution/orders")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .header("X-MFA-Code", testMfaHelper.ensureEnrolledAndGetCode("trader1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientOrderId": "CLI-REJ-001",
                                  "accountId": "ACC-1",
                                  "instrumentId": "INST-AAPL",
                                  "side": "BUY",
                                  "quantity": 100,
                                  "limitPrice": 120.00,
                                  "decisionPrice": 100.00,
                                  "referencePrice": 100.00,
                                  "currentPositionQty": 0,
                                  "strategy": "DIRECT",
                                  "targetVenue": "NASDAQ"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("PRICE_BAND_EXCEEDED"));

        // 2. Valid order -> OPEN, then partial fill -> PARTIALLY_FILLED with implementation shortfall in bps
        String openResp = mockMvc.perform(post("/api/v1/execution/orders")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .header("X-MFA-Code", testMfaHelper.ensureEnrolledAndGetCode("trader1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientOrderId": "CLI-OK-001",
                                  "accountId": "ACC-1",
                                  "instrumentId": "INST-AAPL",
                                  "side": "BUY",
                                  "quantity": 100,
                                  "limitPrice": 102.00,
                                  "decisionPrice": 100.00,
                                  "referencePrice": 100.00,
                                  "currentPositionQty": 0,
                                  "strategy": "ALMGREN_CHRISS",
                                  "targetVenue": "NASDAQ"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("OPEN"))
                .andReturn().getResponse().getContentAsString();

        String orderId = objectMapper.readTree(openResp).get("orderId").asText();

        // Fill 40 @ 100.50 -> +50 bps shortfall for BUY against decisionPrice 100.00
        mockMvc.perform(post("/api/v1/execution/orders/" + orderId + "/fills")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"venue\":\"NASDAQ\",\"quantity\":40,\"price\":100.50}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.implementationShortfallBps").value(50.0));

        // 3. Activate global kill switch as platform ADMIN -> cancels open/partially-filled orders and blocks new orders
        mockMvc.perform(post("/api/v1/execution/kill-switch/activate")
                        .with(httpBasic("admin1", "change-me-admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Exit gate drill\",\"scope\":\"GLOBAL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.killSwitchActive").value(true))
                .andExpect(jsonPath("$.cancelledOrders").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        mockMvc.perform(post("/api/v1/execution/orders")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .header("X-MFA-Code", testMfaHelper.ensureEnrolledAndGetCode("trader1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientOrderId": "CLI-BLOCKED-001",
                                  "accountId": "ACC-1",
                                  "instrumentId": "INST-AAPL",
                                  "side": "BUY",
                                  "quantity": 10,
                                  "limitPrice": 100.00,
                                  "decisionPrice": 100.00,
                                  "referencePrice": 100.00,
                                  "currentPositionQty": 0,
                                  "strategy": "DIRECT",
                                  "targetVenue": "NASDAQ"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("SAFE_MODE_OR_KILL_SWITCH_ACTIVE"));
    }
}
