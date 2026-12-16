package com.finops.platform.dataquality;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class MarketDataParsersTest {

    @Test
    void parsesAllFiveSupportedFormats() {
        var csv = new CsvPriceParser().parse("""
                idType,identifier,price,currency,eventTime
                ISIN,US0378331005,195.25,USD,2026-12-16T14:30:00Z
                """.getBytes(StandardCharsets.UTF_8));
        assertThat(csv).hasSize(1);
        assertThat(csv.getFirst().rawIdentifier()).isEqualTo("US0378331005");
        assertThat(csv.getFirst().price()).isEqualByComparingTo("195.25");

        var fixed = new FixedWidthPriceParser().parse(
                "ISIN            US0378331005    195.25          USD2026-12-16T14:30:00Z\n"
                        .getBytes(StandardCharsets.UTF_8));
        assertThat(fixed).hasSize(1);
        assertThat(fixed.getFirst().idType()).isEqualTo("ISIN");
        assertThat(fixed.getFirst().currency()).isEqualTo("USD");

        var xml = new XmlPriceParser().parse("""
                <prices><tick><idType>CUSIP</idType><identifier>037833100</identifier><price>195.30</price><currency>USD</currency><eventTime>2026-12-16T14:30:00Z</eventTime></tick></prices>
                """.getBytes(StandardCharsets.UTF_8));
        assertThat(xml).hasSize(1);
        assertThat(xml.getFirst().idType()).isEqualTo("CUSIP");

        var fix = new FixPriceParser().parse(
                "8=FIX.4.4|35=W|22=4|48=US0378331005|270=195.40|15=USD|52=20261216-14:30:00|\n"
                        .getBytes(StandardCharsets.UTF_8));
        assertThat(fix).hasSize(1);
        assertThat(fix.getFirst().idType()).isEqualTo("ISIN");
        assertThat(fix.getFirst().price()).isEqualByComparingTo("195.40");

        var swift = new SwiftPriceParser().parse("""
                {1:F01BANKUS33AXXX0000000000}{4:
                :35B:ISIN US0378331005
                :90B::MRKT//ACTU/USD195,50
                :98A::STAT//20261216
                -}
                """.getBytes(StandardCharsets.UTF_8));
        assertThat(swift).hasSize(1);
        assertThat(swift.getFirst().price()).isEqualByComparingTo("195.50");
    }

    @Test
    void computesMadOutlierScoreCorrectly() {
        List<Double> window = List.of(100.0, 101.0, 100.5, 99.5, 100.0, 100.2);
        double normalZ = MadOutlierDetector.computeZScore(100.8, window);
        double spikeZ = MadOutlierDetector.computeZScore(150.0, window);

        assertThat(Math.abs(normalZ)).isLessThan(MadOutlierDetector.DEFAULT_Z_THRESHOLD);
        assertThat(Math.abs(spikeZ)).isGreaterThan(MadOutlierDetector.DEFAULT_Z_THRESHOLD);
    }
}
