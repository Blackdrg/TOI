package com.finops.platform.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.context.annotation.Import(com.finops.platform.TestUserBootstrap.class)
class Phase4RiskIntegrationTest {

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
    private RiskLimitRepository riskLimitRepository;

    @BeforeEach
    void seedData() {
        Instant tsNow = Instant.parse("2026-12-01T00:00:00Z");
        BitemporalTimestamp ts = new BitemporalTimestamp(tsNow, tsNow);

        if (!instrumentRepository.existsById("INST-NVDA")) {
            instrumentRepository.save(new Instrument(
                    "INST-NVDA", "NVDA", "US67066G1040", "CASH_EQUITY", "USD", "US_CASH_EQUITY", ts));
        }
        if (!accountRepository.existsById("ACC-RISK-1")) {
            accountRepository.save(new Account("ACC-RISK-1", "Risk Test Book", "USD", "TENANT-1", ts));
        }
        if (!counterpartyRepository.existsById("CP-RISK-1")) {
            counterpartyRepository.save(new Counterparty("CP-RISK-1", "Prime Broker C", "5493001KJTIIGC8Y1R14", ts));
        }
        if (!riskLimitRepository.existsById("LIM-RISK-1")) {
            riskLimitRepository.save(new RiskLimit(
                    "LIM-RISK-1", "ACC-RISK-1", new BigDecimal("50000.0000"), 0.80,
                    new BigDecimal("10000.0000"), "USD", ts));
        }
    }

    @Test
    void evaluatesExposureDetectsLimitBreachAndRepeatsMonteCarloVarDeterministically() throws Exception {
        // 1. Book a 500-share BUY @ 140.00 (notional = 70,000 > 50,000 limit)
        mockMvc.perform(post("/api/v1/trades")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tradeId": "TRD-RISK-001",
                                  "accountId": "ACC-RISK-1",
                                  "instrumentId": "INST-NVDA",
                                  "counterpartyId": "CP-RISK-1",
                                  "side": "BUY",
                                  "quantity": 500,
                                  "price": 140.00,
                                  "eventTime": "2026-12-16T14:00:00Z",
                                  "sourceSystem": "OMS"
                                }
                                """))
                .andExpect(status().isCreated());

        // 2. Evaluate exposure at mark price 145.00 -> grossExposure = 72,500, PnL = +2,500, 2 limit breaches
        String asOfNow = Instant.now().toString();
        mockMvc.perform(post("/api/v1/risk/exposure")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountId": "ACC-RISK-1",
                                  "asOf": "%s",
                                  "markPricesByInstrument": { "INST-NVDA": 145.00 }
                                }
                                """.formatted(asOfNow)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grossExposure").value(72500.0))
                .andExpect(jsonPath("$.totalPnl").value(2500.0))
                .andExpect(jsonPath("$.limitBreaches.length()").value(2));

        // 3. Run Monte Carlo VaR twice with identical seed -> identical VaR, ES, and inputsHash
        String varBody = """
                {
                  "accountId": "ACC-RISK-1",
                  "method": "MONTE_CARLO",
                  "portfolioValue": 72500.0,
                  "historicalReturns": [-0.02, 0.015, -0.01, 0.008, -0.025, 0.012, -0.005, 0.018, -0.014, 0.009],
                  "confidenceLevel": 0.99,
                  "horizonDays": 1,
                  "randomSeed": 99999,
                  "numPaths": 5000,
                  "currency": "USD"
                }
                """;
        String r1 = mockMvc.perform(post("/api/v1/risk/var")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(varBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String r2 = mockMvc.perform(post("/api/v1/risk/var")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(varBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        JsonNode j1 = objectMapper.readTree(r1);
        JsonNode j2 = objectMapper.readTree(r2);
        assertThat(j1.get("varAmount").asDouble()).isEqualTo(j2.get("varAmount").asDouble());
        assertThat(j1.get("expectedShortfall").asDouble()).isEqualTo(j2.get("expectedShortfall").asDouble());
        assertThat(j1.get("inputsHash").asText()).isEqualTo(j2.get("inputsHash").asText());
        assertThat(j1.get("randomSeed").asLong()).isEqualTo(99999L);

        // 4. Run standard stress suite (GFC_2008, COVID_MAR_2020, etc.)
        mockMvc.perform(post("/api/v1/risk/stress")
                        .with(httpBasic("compliance1", "change-me-compliance"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grossExposure\":72500.0,\"netExposure\":72500.0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].scenarioName").value("GFC_2008"))
                .andExpect(jsonPath("$.length()").value(4));
    }
}
