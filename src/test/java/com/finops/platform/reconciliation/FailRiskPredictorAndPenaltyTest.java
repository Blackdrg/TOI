package com.finops.platform.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class FailRiskPredictorAndPenaltyTest {

    @Test
    void predictsHigherFailProbabilityForBrokenTradeAndTrainsOnHistory() {
        var predictor = new FailRiskPredictor();
        var lowRisk = predictor.predict(new FailRiskPredictor.FailFeatures(false, false, false, false, 0.01));
        var highRisk = predictor.predict(new FailRiskPredictor.FailFeatures(true, true, true, true, 0.40));

        assertThat(highRisk.probability()).isGreaterThan(lowRisk.probability());
        assertThat(highRisk.reasons()).isNotEmpty();

        // Fit on small labelled dataset
        predictor.fit(
                List.of(
                        new FailRiskPredictor.FailFeatures(false, false, false, false, 0.0),
                        new FailRiskPredictor.FailFeatures(true, true, true, true, 0.5)),
                List.of(false, true),
                0.1,
                50);
        var updatedHigh = predictor.predict(new FailRiskPredictor.FailFeatures(true, true, true, true, 0.5));
        assertThat(updatedHigh.probability()).isGreaterThan(0.8);
    }

    @Test
    void calculatesMarketSpecificPenaltiesAndFinancingCost() {
        var calc = new FailPenaltyCalculator();
        var eur = calc.calculate(new BigDecimal("1000000.00"), "EUR", 2);
        // EUR: 1 bps/day * 2 days = 200.0000; financing = 1,000,000 * 0.04 * 2 / 360 = 222.2222
        assertThat(eur.estimatedPenalty()).isEqualByComparingTo("200.0000");
        assertThat(eur.financingCost()).isEqualByComparingTo("222.2222");

        var usd = calc.calculate(new BigDecimal("1000000.00"), "USD", 1);
        assertThat(usd.estimatedPenalty()).isEqualByComparingTo("0.0000");
        assertThat(usd.financingCost()).isGreaterThan(BigDecimal.ZERO);
    }
}
