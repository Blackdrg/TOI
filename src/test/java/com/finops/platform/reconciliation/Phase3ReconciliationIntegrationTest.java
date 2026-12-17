package com.finops.platform.reconciliation;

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
@org.springframework.context.annotation.Import(com.finops.platform.TestUserBootstrap.class)
class Phase3ReconciliationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InstrumentRepository instrumentRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private com.finops.platform.security.UserManagementService userManagementService;

    @Autowired
    private com.finops.platform.security.TotpMfaService mfaService;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @BeforeEach
    void seedRefData() {
        Instant seedTime = Instant.parse("2026-12-01T00:00:00Z");
        BitemporalTimestamp ts = new BitemporalTimestamp(seedTime, seedTime);

        if (!instrumentRepository.existsById("INST-MSFT")) {
            instrumentRepository.save(new Instrument(
                    "INST-MSFT", "MSFT", "US5949181045", "CASH_EQUITY", "USD", "US_CASH_EQUITY", ts));
        }
        if (!accountRepository.existsById("ACC-RECON-1")) {
            accountRepository.save(new Account("ACC-RECON-1", "Recon Equities Book", "USD", "TENANT-1", ts));
        }
        if (!counterpartyRepository.existsById("CP-RECON-1")) {
            counterpartyRepository.save(new Counterparty("CP-RECON-1", "Clearing Broker B", "5493001KJTIIGC8Y1R13", ts));
        }
    }

    @Test
    void matchesExactAndOneToManyAndRoutesMissingBookingToHumanApprovedExceptionQueue() throws Exception {
        // 1. Book two internal trades: TRD-REC-1 (qty 100 @ 420.00) and TRD-REC-2 (qty 300 @ 421.00)
        mockMvc.perform(post("/api/v1/trades")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tradeId": "TRD-REC-1",
                                  "accountId": "ACC-RECON-1",
                                  "instrumentId": "INST-MSFT",
                                  "counterpartyId": "CP-RECON-1",
                                  "side": "BUY",
                                  "quantity": 100,
                                  "price": 420.00,
                                  "eventTime": "2026-12-16T15:00:00Z",
                                  "sourceSystem": "OMS"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/trades")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tradeId": "TRD-REC-2",
                                  "accountId": "ACC-RECON-1",
                                  "instrumentId": "INST-MSFT",
                                  "counterpartyId": "CP-RECON-1",
                                  "side": "BUY",
                                  "quantity": 300,
                                  "price": 421.00,
                                  "eventTime": "2026-12-16T15:05:00Z",
                                  "sourceSystem": "OMS"
                                }
                                """))
                .andExpect(status().isCreated());

        // 2. Ingest exact confirmation for TRD-REC-1
        ingestConf("EXT-EXACT-1", 100, 420.00);

        // 3. Ingest 2 split confirmations summing to 300 @ 421.00 for TRD-REC-2 (one-to-many)
        ingestConf("EXT-SPLIT-1", 120, 421.00);
        ingestConf("EXT-SPLIT-2", 180, 421.00);

        // 4. Ingest an unbooked external confirmation (missing booking break)
        ingestConf("EXT-MISSING-1", 50, 425.00);

        // 5. Run layered reconciliation
        mockMvc.perform(post("/api/v1/reconciliation/run")
                        .with(httpBasic("ops_maker", "change-me-maker")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exactMatches").value(1))
                .andExpect(jsonPath("$.oneToManyMatches").value(1))
                .andExpect(jsonPath("$.exceptionsOpened").value(1));

        // 6. Inspect open exception and approve fix as OPS_CHECKER
        String excResp = mockMvc.perform(get("/api/v1/reconciliation/exceptions/open")
                        .with(httpBasic("ops_checker", "change-me-checker")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].breakType").value("MISSING_BOOKING"))
                .andExpect(jsonPath("$[0].failProbability").isNumber())
                .andReturn().getResponse().getContentAsString();

        JsonNode exceptions = objectMapper.readTree(excResp);
        assertThat(exceptions).hasSize(1);
        String exceptionId = exceptions.get(0).get("exceptionId").asText();

        String checkerSecret = userManagementService.enrollMfa("ops_checker", "admin1");
        int checkerCode = mfaService.generateCodeForStep(checkerSecret, Instant.now().getEpochSecond() / 30);
        mockMvc.perform(post("/api/v1/reconciliation/exceptions/" + exceptionId + "/decide")
                        .with(httpBasic("ops_checker", "change-me-checker"))
                        .header("X-MFA-Code", checkerCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approve\":true,\"note\":\"Desk confirmed missing ticket booked\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED_FIX"));
    }

    private void ingestConf(String ref, int qty, double price) throws Exception {
        String body = """
                {
                  "externalRef": "%s",
                  "sourceSystem": "CUSTODIAN_SWIFT",
                  "accountId": "ACC-RECON-1",
                  "instrumentId": "INST-MSFT",
                  "counterpartyId": "CP-RECON-1",
                  "side": "BUY",
                  "quantity": %d,
                  "price": %.2f,
                  "currency": "USD",
                  "tradeDate": "2026-12-16",
                  "settlementDate": "2026-12-17",
                  "settlementInstruction": "DTC-0050",
                  "eventTime": "2026-12-16T15:10:00Z"
                }
                """.formatted(ref, qty, price);
        mockMvc.perform(post("/api/v1/reconciliation/confirmations")
                        .with(httpBasic("ops_maker", "change-me-maker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }
}
