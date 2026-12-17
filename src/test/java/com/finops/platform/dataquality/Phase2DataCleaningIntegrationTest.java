package com.finops.platform.dataquality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.referencedata.CorporateAction;
import com.finops.platform.referencedata.CorporateActionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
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
class Phase2DataCleaningIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InstrumentIdentifierRepository identifierRepository;

    @Autowired
    private CorporateActionRepository corporateActionRepository;

    @Autowired
    private com.finops.platform.security.UserManagementService userManagementService;

    @Autowired
    private com.finops.platform.security.TotpMfaService mfaService;

    @Autowired
    private RawIngestFileRepository rawFileRepository;

    @BeforeEach
    void seedIdentifiersAndCorporateActions() {
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        BitemporalTimestamp ts = new BitemporalTimestamp(now, now);

        if (!identifierRepository.existsById("MAP-AAPL-ISIN")) {
            identifierRepository.save(new InstrumentIdentifier(
                    "MAP-AAPL-ISIN", "INST-AAPL", "ISIN", "US0378331005",
                    LocalDate.of(2020, 1, 1), null, ts));
        }
        if (!corporateActionRepository.existsById("CA-AAPL-SPLIT-2026")) {
            // 2-for-1 split on 2026-12-10: historical prices before 2026-12-10 should be halved in adjustedPrice
            corporateActionRepository.save(new CorporateAction(
                    "CA-AAPL-SPLIT-2026", "INST-AAPL", "SPLIT",
                    LocalDate.of(2026, 12, 10), new BigDecimal("2.0"), null, "USD", ts));
        }
    }

    @Test
    void cleansPricesDetectsMadOutlierPreservesRawFileAndQueuesCrossSourceConflict() throws Exception {
        // 1. Ingest 5 baseline valid prices + 1 spike outlier from PRIMARY_EXCHANGE
        String csvPayload = """
                idType,identifier,price,currency,eventTime
                ISIN,US0378331005,200.00,USD,2026-12-05T16:00:00Z
                ISIN,US0378331005,201.00,USD,2026-12-06T16:00:00Z
                ISIN,US0378331005,199.50,USD,2026-12-07T16:00:00Z
                ISIN,US0378331005,200.50,USD,2026-12-08T16:00:00Z
                ISIN,US0378331005,200.25,USD,2026-12-09T16:00:00Z
                ISIN,US0378331005,999.00,USD,2026-12-11T16:00:00Z
                """;

        String ingest1Req = objectMapper.writeValueAsString(new DataQualityController.IngestFileRequest(
                "PRIMARY_EXCHANGE", FileFormat.CSV, "prices_primary.csv", csvPayload));

        String ingest1Resp = mockMvc.perform(post("/api/v1/data-quality/ingest")
                        .with(httpBasic("ops_maker", "change-me-maker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingest1Req))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.validCount").value(5))
                .andExpect(jsonPath("$.flaggedCount").value(1))
                .andReturn().getResponse().getContentAsString();

        JsonNode ingest1Json = objectMapper.readTree(ingest1Resp);
        String fileId = ingest1Json.get("fileId").asText();
        assertThat(rawFileRepository.findById(fileId)).isPresent();
        assertThat(new String(rawFileRepository.findById(fileId).get().getRawContent())).isEqualTo(csvPayload);

        // Verify unadjusted (200.00) vs split-adjusted (100.00) on pre-split date 2026-12-05
        mockMvc.perform(get("/api/v1/data-quality/prices/INST-AAPL")
                        .with(httpBasic("compliance1", "change-me-compliance")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unadjustedPrice").value(200.0))
                .andExpect(jsonPath("$[0].adjustedPrice").value(100.0))
                .andExpect(jsonPath("$[5].qualityFlag").value("OUTLIER"));

        // 2. Ingest conflicting price from VENDOR_B at 2026-12-05T16:00:00Z (202.00 vs 200.00)
        String fixPayload = "8=FIX.4.4|35=W|22=4|48=US0378331005|270=202.00|15=USD|52=20261205-16:00:00|\n";
        String ingest2Req = objectMapper.writeValueAsString(new DataQualityController.IngestFileRequest(
                "VENDOR_B", FileFormat.FIX, "vendor_b.fix", fixPayload));

        mockMvc.perform(post("/api/v1/data-quality/ingest")
                        .with(httpBasic("ops_maker", "change-me-maker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingest2Req))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.conflictCount").value(1));

        // 3. Verify conflict is in review queue with PRIMARY_EXCHANGE ranked as preferred, and resolve it
        String conflictsResp = mockMvc.perform(get("/api/v1/data-quality/conflicts/open")
                        .with(httpBasic("ops_checker", "change-me-checker")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode conflicts = objectMapper.readTree(conflictsResp);
        assertThat(conflicts.size()).isGreaterThanOrEqualTo(2);
        String lastConflictId = conflicts.get(conflicts.size() - 1).get("conflictId").asText();

        String checkerSecret = userManagementService.enrollMfa("ops_checker", "admin1");
        int checkerCode = mfaService.generateCodeForStep(checkerSecret, Instant.now().getEpochSecond() / 30);
        mockMvc.perform(post("/api/v1/data-quality/conflicts/" + lastConflictId + "/resolve")
                        .with(httpBasic("ops_checker", "change-me-checker"))
                        .header("X-MFA-Code", checkerCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chosenSource\":\"PRIMARY_EXCHANGE\",\"chosenValue\":\"200.00\",\"note\":\"Exchange official close\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }
}
