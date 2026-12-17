package com.finops.platform.surveillance;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.TestUserBootstrap;
import com.finops.platform.ledger.Side;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class StageESurveillanceHardeningTest {

    @Autowired
    private SurveillanceService surveillanceService;

    @Autowired
    private SurveillanceScheduler scheduler;

    @Autowired
    private OrderBookReplayBuilder bookReplayBuilder;

    @Autowired
    private com.finops.platform.referencedata.AccountRepository accountRepository;

    @Test
    void ingestsLifecycleEventsScansOnScheduleAndReplaysBookState() {
        Instant t0 = Instant.parse("2026-12-16T14:00:00Z");
        accountRepository.save(new com.finops.platform.referencedata.Account(
                "ACC-E1", "Surveillance E1", "USD", "TENANT-1",
                new com.finops.platform.common.BitemporalTimestamp(t0, t0)));

        // Ingest NEW -> MODIFY -> CANCEL -> FILL (wash trade pair)
        surveillanceService.ingestOrderEvent(new SurveillanceDetector.OrderEvent(
                "E-1", "ACC-E1", "AAPL", "TR1", Side.BUY, new BigDecimal("100"), new BigDecimal("195.00"), "NEW", false, t0), "trader1");
        surveillanceService.ingestOrderEvent(new SurveillanceDetector.OrderEvent(
                "E-1", "ACC-E1", "AAPL", "TR1", Side.BUY, new BigDecimal("100"), new BigDecimal("195.00"), "FILL", false, t0.plusSeconds(5)), "trader1");
        surveillanceService.ingestOrderEvent(new SurveillanceDetector.OrderEvent(
                "E-2", "ACC-E1", "AAPL", "TR1", Side.SELL, new BigDecimal("100"), new BigDecimal("195.00"), "FILL", false, t0.plusSeconds(15)), "trader1");

        int opened = scheduler.scanPending();
        assertThat(opened).isGreaterThanOrEqualTo(1);
        // Second scan finds 0 unprocessed events
        assertThat(scheduler.scanPending()).isEqualTo(0);

        // Verify OrderBookReplayBuilder tracks resting bid/ask quantities across NEW, MODIFY, CANCEL, FILL
        var steps = bookReplayBuilder.replay(List.of(
                new SurveillanceDetector.OrderEvent("B1", "A", "AAPL", "T", Side.BUY, new BigDecimal("100"), new BigDecimal("195"), "NEW", false, t0),
                new SurveillanceDetector.OrderEvent("B1", "A", "AAPL", "T", Side.BUY, new BigDecimal("150"), new BigDecimal("195"), "MODIFY", false, t0.plusSeconds(1)),
                new SurveillanceDetector.OrderEvent("B1", "A", "AAPL", "T", Side.BUY, new BigDecimal("150"), new BigDecimal("195"), "CANCEL", false, t0.plusSeconds(2))));
        assertThat(steps).hasSize(3);
        assertThat(steps.get(1).restingBidQty()).isEqualByComparingTo("150");
        assertThat(steps.get(2).openOrdersInBook()).isEqualTo(0);
    }

    @Test
    void evaluatesPositiveAndNegativeScenariosForEveryRuleWithPrecisionAndRecall() {
        Instant tMid = Instant.parse("2026-12-16T15:00:00Z");
        Instant tClose = Instant.parse("2026-12-16T20:58:00Z");
        List<Double> normalVols = List.of(100.0, 110.0, 95.0, 105.0, 102.0);

        List<SurveillanceService.LabeledScenario> benchmark = List.of(
                // 1. WASH_TRADE: Positive vs Negative (different accounts)
                new SurveillanceService.LabeledScenario("wash-pos", SurveillanceRuleType.WASH_TRADE, true, List.of(
                        ev("W1", "ACC-1", Side.BUY, 100, 195, "FILL", false, tMid),
                        ev("W2", "ACC-1", Side.SELL, 100, 195, "FILL", false, tMid.plusSeconds(10))), normalVols),
                new SurveillanceService.LabeledScenario("wash-neg", SurveillanceRuleType.WASH_TRADE, false, List.of(
                        ev("W3", "ACC-1", Side.BUY, 100, 195, "FILL", false, tMid),
                        ev("W4", "ACC-2", Side.SELL, 100, 195, "FILL", false, tMid.plusSeconds(10))), normalVols),

                // 2. SPOOFING: Positive vs Negative (cancel after 20s > 5s threshold)
                new SurveillanceService.LabeledScenario("spoof-pos", SurveillanceRuleType.SPOOFING, true, List.of(
                        ev("S1", "ACC-1", Side.SELL, 500, 195, "NEW", false, tMid),
                        ev("S1", "ACC-1", Side.SELL, 500, 195, "CANCEL", false, tMid.plusSeconds(2)),
                        ev("S2", "ACC-1", Side.BUY, 100, 195, "FILL", false, tMid.plusSeconds(5))), normalVols),
                new SurveillanceService.LabeledScenario("spoof-neg", SurveillanceRuleType.SPOOFING, false, List.of(
                        ev("S3", "ACC-1", Side.SELL, 500, 195, "NEW", false, tMid),
                        ev("S3", "ACC-1", Side.SELL, 500, 195, "CANCEL", false, tMid.plusSeconds(20)),
                        ev("S4", "ACC-1", Side.BUY, 100, 195, "FILL", false, tMid.plusSeconds(25))), normalVols),

                // 3. LAYERING: Positive (3 levels) vs Negative (2 levels)
                new SurveillanceService.LabeledScenario("layer-pos", SurveillanceRuleType.LAYERING, true, List.of(
                        ev("L1", "ACC-1", Side.BUY, 100, 190, "CANCEL", false, tMid),
                        ev("L2", "ACC-1", Side.BUY, 100, 191, "CANCEL", false, tMid.plusSeconds(1)),
                        ev("L3", "ACC-1", Side.BUY, 100, 192, "CANCEL", false, tMid.plusSeconds(2))), normalVols),
                new SurveillanceService.LabeledScenario("layer-neg", SurveillanceRuleType.LAYERING, false, List.of(
                        ev("L4", "ACC-1", Side.BUY, 100, 190, "CANCEL", false, tMid),
                        ev("L5", "ACC-1", Side.BUY, 100, 191, "CANCEL", false, tMid.plusSeconds(1))), normalVols),

                // 4. FRONT_RUNNING: Positive vs Negative (client order BEFORE prop fill)
                new SurveillanceService.LabeledScenario("front-pos", SurveillanceRuleType.FRONT_RUNNING, true, List.of(
                        ev("P1", "ACC-P", Side.BUY, 100, 195, "FILL", false, tMid),
                        ev("C1", "ACC-C", Side.BUY, 5000, 195, "NEW", true, tMid.plusSeconds(10))), normalVols),
                new SurveillanceService.LabeledScenario("front-neg", SurveillanceRuleType.FRONT_RUNNING, false, List.of(
                        ev("C2", "ACC-C", Side.BUY, 5000, 195, "NEW", true, tMid),
                        ev("P2", "ACC-P", Side.BUY, 100, 195, "FILL", false, tMid.plusSeconds(10))), normalVols),

                // 5. MARKING_THE_CLOSE: Positive vs Negative (mid-day fill)
                new SurveillanceService.LabeledScenario("close-pos", SurveillanceRuleType.MARKING_THE_CLOSE, true, List.of(
                        ev("M1", "ACC-1", Side.BUY, 100, 195, "FILL", false, tClose)), normalVols),
                new SurveillanceService.LabeledScenario("close-neg", SurveillanceRuleType.MARKING_THE_CLOSE, false, List.of(
                        ev("M2", "ACC-1", Side.BUY, 100, 195, "FILL", false, tMid)), normalVols),

                // 6. UNUSUAL_VOLUME: Positive (1000 vs ~102) vs Negative (105 vs ~102)
                new SurveillanceService.LabeledScenario("vol-pos", SurveillanceRuleType.UNUSUAL_VOLUME, true, List.of(
                        ev("V1", "ACC-1", Side.BUY, 1000, 195, "FILL", false, tMid)), normalVols),
                new SurveillanceService.LabeledScenario("vol-neg", SurveillanceRuleType.UNUSUAL_VOLUME, false, List.of(
                        ev("V2", "ACC-1", Side.BUY, 105, 195, "FILL", false, tMid)), normalVols)
        );

        var metrics = surveillanceService.evaluateLabeledBenchmark(benchmark, LocalTime.of(21, 0), 3.0);
        assertThat(metrics.precision()).isEqualTo(1.0);
        assertThat(metrics.recall()).isEqualTo(1.0);
        assertThat(metrics.trueAlerts()).isEqualTo(6);
    }

    private static SurveillanceDetector.OrderEvent ev(
            String id, String acc, Side side, int qty, double px, String type, boolean client, Instant ts) {
        return new SurveillanceDetector.OrderEvent(
                id, acc, "AAPL", "TR1", side, BigDecimal.valueOf(qty), BigDecimal.valueOf(px), type, client, ts);
    }
}
