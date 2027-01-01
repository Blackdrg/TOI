package com.finops.platform.surveillance;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.ledger.Side;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class SurveillanceDetectorTest {

    private final SurveillanceDetector detector = new SurveillanceDetector(new StatisticalBaseline());

    @Test
    void detectsAllSixAbusePatterns() {
        Instant t0 = Instant.parse("2026-12-16T20:57:00Z"); // 3 minutes before 21:00 UTC close

        List<SurveillanceDetector.OrderEvent> events = List.of(
                // Wash trade: BUY and SELL same qty & price within 60s in ACC-1
                new SurveillanceDetector.OrderEvent("O1", "ACC-1", "AAPL", "TR1", Side.BUY,
                        new BigDecimal("100"), new BigDecimal("195.00"), "FILL", false, t0),
                new SurveillanceDetector.OrderEvent("O2", "ACC-1", "AAPL", "TR1", Side.SELL,
                        new BigDecimal("100"), new BigDecimal("195.00"), "FILL", false, t0.plusSeconds(10)),

                // Spoofing: NEW SELL cancelled in 2s followed by BUY FILL in ACC-2
                new SurveillanceDetector.OrderEvent("O3", "ACC-2", "MSFT", "TR2", Side.SELL,
                        new BigDecimal("5000"), new BigDecimal("420.50"), "NEW", false, t0.plusSeconds(20)),
                new SurveillanceDetector.OrderEvent("O3", "ACC-2", "MSFT", "TR2", Side.SELL,
                        new BigDecimal("5000"), new BigDecimal("420.50"), "CANCEL", false, t0.plusSeconds(22)),
                new SurveillanceDetector.OrderEvent("O4", "ACC-2", "MSFT", "TR2", Side.BUY,
                        new BigDecimal("200"), new BigDecimal("420.00"), "FILL", false, t0.plusSeconds(25)),

                // Layering: 3 cancelled orders at 3 different price levels in ACC-3
                new SurveillanceDetector.OrderEvent("L1", "ACC-3", "NVDA", "TR3", Side.BUY,
                        new BigDecimal("300"), new BigDecimal("139.00"), "CANCEL", false, t0.plusSeconds(30)),
                new SurveillanceDetector.OrderEvent("L2", "ACC-3", "NVDA", "TR3", Side.BUY,
                        new BigDecimal("300"), new BigDecimal("139.10"), "CANCEL", false, t0.plusSeconds(31)),
                new SurveillanceDetector.OrderEvent("L3", "ACC-3", "NVDA", "TR3", Side.BUY,
                        new BigDecimal("300"), new BigDecimal("139.20"), "CANCEL", false, t0.plusSeconds(32)),

                // Front running: prop FILL precedes client order in same direction within 30s
                new SurveillanceDetector.OrderEvent("P1", "ACC-PROP", "TSLA", "TR4", Side.BUY,
                        new BigDecimal("1000"), new BigDecimal("250.00"), "FILL", false, t0.plusSeconds(40)),
                new SurveillanceDetector.OrderEvent("C1", "ACC-CLIENT", "TSLA", "TR4", Side.BUY,
                        new BigDecimal("10000"), new BigDecimal("250.10"), "NEW", true, t0.plusSeconds(50))
        );

        var alerts = detector.evaluateOrderStream(
                events,
                List.of(100.0, 120.0, 110.0, 95.0, 105.0),
                LocalTime.of(21, 0),
                3.0);

        var types = alerts.stream().map(SurveillanceDetector.DetectedAlert::alertType).toList();
        assertThat(types).contains(
                SurveillanceRuleType.WASH_TRADE,
                SurveillanceRuleType.SPOOFING,
                SurveillanceRuleType.LAYERING,
                SurveillanceRuleType.FRONT_RUNNING,
                SurveillanceRuleType.MARKING_THE_CLOSE,
                SurveillanceRuleType.UNUSUAL_VOLUME);
    }

    @Test
    void detectsAndRejectsEightNewPatterns() {
        var detector = new SurveillanceDetector(new StatisticalBaseline());
        Instant now = Instant.now();

        assertThat(detector.detectInsiderDealing(true, now.minusSeconds(3600), now)).isTrue();
        assertThat(detector.detectInsiderDealing(false, now.minusSeconds(3600), now)).isFalse();

        assertThat(detector.detectEtfDivergence(new BigDecimal("105"), new BigDecimal("100"), new BigDecimal("0.02"))).isTrue();
        assertThat(detector.detectEtfDivergence(new BigDecimal("101"), new BigDecimal("100"), new BigDecimal("0.02"))).isFalse();

        assertThat(detector.detectRumourBased(new BigDecimal("3.0"), true, true)).isTrue();
        assertThat(detector.detectRumourBased(new BigDecimal("1.5"), true, true)).isFalse();

        assertThat(detector.detectCrossAsset(true, new BigDecimal("0.06"), new BigDecimal("0.03"))).isTrue();
        assertThat(detector.detectCrossAsset(false, new BigDecimal("0.06"), new BigDecimal("0.03"))).isFalse();

        assertThat(detector.detectPriceSpikeGap(new BigDecimal("0.08"), new BigDecimal("0.04"), true)).isTrue();
        assertThat(detector.detectPriceSpikeGap(new BigDecimal("0.02"), new BigDecimal("0.04"), true)).isFalse();

        assertThat(detector.detectOffMarketPrice(new BigDecimal("110"), new BigDecimal("99"), new BigDecimal("101"), new BigDecimal("0.02"))).isTrue();
        assertThat(detector.detectOffMarketPrice(new BigDecimal("100"), new BigDecimal("99"), new BigDecimal("101"), new BigDecimal("0.02"))).isFalse();

        assertThat(detector.detectConcentration(new BigDecimal("0.30"), new BigDecimal("0.20"))).isTrue();
        assertThat(detector.detectConcentration(new BigDecimal("0.15"), new BigDecimal("0.20"))).isFalse();

        assertThat(detector.detectMomentumIgnition(6, true, true)).isTrue();
        assertThat(detector.detectMomentumIgnition(2, true, true)).isFalse();
    }
}
