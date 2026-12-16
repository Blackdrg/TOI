package com.finops.platform.execution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.finops.platform.ledger.Side;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExecutionAlgosAndImpactTest {

    @Test
    void schedulesTwapVwapPovAndAlmgrenChrissCorrectly() {
        var engine = new ExecutionAlgorithmEngine();

        var twap = engine.twapSchedule(1000.0, 4);
        assertThat(twap).containsExactly(250.0, 250.0, 250.0, 250.0);

        var vwap = engine.vwapSchedule(1000.0, new double[]{1.0, 2.0, 1.0});
        assertThat(vwap).containsExactly(250.0, 500.0, 250.0);

        var pov = engine.povSchedule(500.0, new double[]{2000.0, 2000.0, 2000.0}, 0.20);
        assertThat(pov).containsExactly(400.0, 100.0, 0.0);

        var ac = engine.almgrenChrissSchedule(1000.0, 1.0, 2.0, 5);
        assertThat(ac).hasSize(5);
        assertThat(ac.stream().mapToDouble(Double::doubleValue).sum()).isCloseTo(1000.0, within(1e-6));
        // Positive urgency front-loads execution: first slice > last slice
        assertThat(ac.getFirst()).isGreaterThan(ac.getLast());
    }

    @Test
    void fitsSquareRootMarketImpactAndRoutesMultiVenueOrders() {
        var impact = new MarketImpactModel();
        // True Y = 0.80: impact = 0.80 * 0.02 * sqrt(0.01) = 0.0016
        double fittedY = impact.fitFromFills(List.of(
                new MarketImpactModel.ImpactObservation(10_000, 1_000_000, 0.02, 0.0016),
                new MarketImpactModel.ImpactObservation(40_000, 1_000_000, 0.02, 0.0032)));
        assertThat(fittedY).isCloseTo(0.80, within(1e-6));
        assertThat(impact.estimateImpact(10_000, 1_000_000, 0.02)).isCloseTo(0.0016, within(1e-6));

        var router = new SmartOrderRouter();
        var bestBuy = router.selectBestVenue(Side.BUY, new BigDecimal("100"), List.of(
                new SmartOrderRouter.VenueQuote("NASDAQ", new BigDecimal("195.10"), new BigDecimal("500"), new BigDecimal("0.003")),
                new SmartOrderRouter.VenueQuote("NYSE", new BigDecimal("195.08"), new BigDecimal("500"), new BigDecimal("0.002"))));
        assertThat(bestBuy.venue()).isEqualTo("NYSE");
    }

    @Test
    void enforcesStrictOrderStateMachine() {
        assertThat(OrderState.NEW.canTransitionTo(OrderState.PENDING_NEW)).isTrue();
        assertThat(OrderState.FILLED.canTransitionTo(OrderState.CANCELLED)).isFalse();
        var order = new ExecutionOrder(
                "O1", "C1", "A1", "I1", Side.BUY,
                new BigDecimal("100"), new BigDecimal("100"), new BigDecimal("100"),
                ExecutionStrategy.DIRECT, "NASDAQ",
                new com.finops.platform.common.BitemporalTimestamp(java.time.Instant.now(), java.time.Instant.now()));
        assertThatThrownBy(() -> order.transitionTo(OrderState.FILLED))
                .isInstanceOf(IllegalStateException.class);
    }
}
