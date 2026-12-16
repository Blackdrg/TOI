package com.finops.platform.dataquality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finops.platform.TestUserBootstrap;
import com.finops.platform.common.BitemporalTimestamp;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class StageBDataQualityHardeningTest {

    @Autowired
    private DataCleaningService cleaningService;

    @Autowired
    private InstrumentIdentifierRepository identifierRepository;

    @Test
    void parsesIso20022AndHandlesMalformedRecordsWithoutCrashing() {
        var isoParser = new Iso20022PriceParser();
        byte[] isoXml = """
                <Document>
                  <SctyPric>
                    <ISIN>US0378331005</ISIN>
                    <Val Ccy="USD">198.50</Val>
                    <DtTm>2026-12-16T16:00:00Z</DtTm>
                  </SctyPric>
                </Document>
                """.getBytes(StandardCharsets.UTF_8);
        var parsed = isoParser.parse(isoXml);
        assertThat(parsed).hasSize(1);
        assertThat(parsed.getFirst().idType()).isEqualTo("ISIN");
        assertThat(parsed.getFirst().price()).isEqualByComparingTo("198.50");
        assertThat(parsed.getFirst().currency()).isEqualTo("USD");

        // Malformed CSV (bad number & bad date) -> captured as null fields, never throws NumberFormatException
        var badCsv = new CsvPriceParser().parse("""
                idType,identifier,price,currency,eventTime
                ISIN,US0378331005,NOT_A_NUMBER,USD,BAD_DATE
                """.getBytes(StandardCharsets.UTF_8));
        assertThat(badCsv).hasSize(1);
        assertThat(badCsv.getFirst().price()).isNull();
        assertThat(badCsv.getFirst().eventTime()).isNull();

        // Malformed FIX -> captured safely
        var badFix = new FixPriceParser().parse("8=FIX.4.4|48=US0378331005|270=BAD|52=BAD|\n".getBytes(StandardCharsets.UTF_8));
        assertThat(badFix).hasSize(1);
        assertThat(badFix.getFirst().price()).isNull();

        // Malformed XML -> throws IllegalArgumentException
        assertThatThrownBy(() -> isoParser.parse("<Document><broken>".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void handlesZeroMadWithoutInfinityOrNaN() {
        List<Double> identical = List.of(100.0, 100.0, 100.0, 100.0);
        double sameZ = MadOutlierDetector.computeZScore(100.0, identical);
        double spikeZ = MadOutlierDetector.computeZScore(105.0, identical);
        assertThat(sameZ).isEqualTo(0.0);
        assertThat(Double.isFinite(spikeZ)).isTrue();
        assertThat(spikeZ).isGreaterThan(MadOutlierDetector.DEFAULT_Z_THRESHOLD);
    }

    @Test
    void detectsStaleDuplicateIncompleteOutOfRangeAndAppliesSymbolChange() {
        Instant now = Instant.parse("2026-12-16T16:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(now, now);
        if (!identifierRepository.existsById("MAP-SYM-OLD")) {
            identifierRepository.save(new InstrumentIdentifier(
                    "MAP-SYM-OLD", "INST-FB", "EXCHANGE_SYMBOL", "FB",
                    LocalDate.of(2020, 1, 1), null, bt));
        }

        // Symbol change FB -> META effective 2026-12-10
        cleaningService.applySymbolChange("INST-FB", "EXCHANGE_SYMBOL", "FB", "META",
                LocalDate.of(2026, 12, 10), "ops_maker");
        assertThat(identifierRepository.findEffective("EXCHANGE_SYMBOL", "FB", LocalDate.of(2026, 12, 9))).isPresent();
        assertThat(identifierRepository.findEffective("EXCHANGE_SYMBOL", "FB", LocalDate.of(2026, 12, 10))).isEmpty();
        assertThat(identifierRepository.findEffective("EXCHANGE_SYMBOL", "META", LocalDate.of(2026, 12, 10))).isPresent();

        // Ingest file with valid, duplicate, stale, out-of-range, and incomplete lines
        String csv = """
                idType,identifier,price,currency,eventTime
                EXCHANGE_SYMBOL,META,500.00,USD,2026-12-16T15:00:00Z
                EXCHANGE_SYMBOL,META,500.00,USD,2026-12-16T15:00:00Z
                EXCHANGE_SYMBOL,FB,501.00,USD,2026-01-01T15:00:00Z
                EXCHANGE_SYMBOL,META,-10.00,USD,2026-12-16T15:05:00Z
                EXCHANGE_SYMBOL,META,BAD_PX,USD,2026-12-16T15:10:00Z
                """;
        var res = cleaningService.ingestPriceFile("PRIMARY_EXCHANGE", FileFormat.CSV, "stage_b.csv",
                csv.getBytes(StandardCharsets.UTF_8), now, "ops_maker");

        assertThat(res.validCount()).isEqualTo(1);
        assertThat(res.flaggedCount()).isEqualTo(4);
        assertThat(res.prices().stream().map(CleanedPrice::getQualityFlag).toList())
                .containsExactly(QualityFlag.VALID, QualityFlag.DUPLICATE, QualityFlag.STALE, QualityFlag.OUT_OF_RANGE);
    }
}
