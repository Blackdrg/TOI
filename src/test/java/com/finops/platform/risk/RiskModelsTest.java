package com.finops.platform.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class RiskModelsTest {

    @Test
    void blackScholesSatisfiesPutCallParityAndMatchesBinomialTree() {
        var model = new OptionPricingModel();
        double s = 100.0, k = 100.0, t = 1.0, r = 0.05, vol = 0.20;

        var call = model.blackScholes(OptionPricingModel.OptionType.CALL, s, k, t, r, vol);
        var put = model.blackScholes(OptionPricingModel.OptionType.PUT, s, k, t, r, vol);

        // Put-call parity: C - P = S - K * e^(-rT)
        double parityLhs = call.price() - put.price();
        double parityRhs = s - k * Math.exp(-r * t);
        assertThat(parityLhs).isCloseTo(parityRhs, within(1e-6));
        assertThat(call.delta()).isCloseTo(0.6368, within(1e-3));
        assertThat(call.gamma()).isGreaterThan(0.0);
        assertThat(call.vega()).isGreaterThan(0.0);

        double crrEuroCall = model.binomialCrr(OptionPricingModel.OptionType.CALL, s, k, t, r, vol, 200, false);
        assertThat(crrEuroCall).isCloseTo(call.price(), within(0.05));
    }

    @Test
    void monteCarloVarIsRepeatableWithSameSeedAndEsExceedsVar() {
        var engine = new VarEngine();
        var run1 = engine.monteCarlo(1_000_000.0, 0.02, 0.99, 1, 12345L, 5_000);
        var run2 = engine.monteCarlo(1_000_000.0, 0.02, 0.99, 1, 12345L, 5_000);

        assertThat(run1.var()).isEqualTo(run2.var());
        assertThat(run1.expectedShortfall()).isEqualTo(run2.expectedShortfall());
        assertThat(run1.expectedShortfall()).isGreaterThanOrEqualTo(run1.var());
    }

    @Test
    void shrinkageCorrelationPreservesUnitDiagonalAndEwmaRespondsToVolatility() {
        var volModel = new VolatilityAndCorrelationModel();
        double vol = volModel.ewmaVolatility(new double[]{0.01, -0.02, 0.015, -0.03, 0.02}, 0.94);
        assertThat(vol).isGreaterThan(0.0);

        double[][] returns = {
                {0.01, -0.02, 0.015, -0.01},
                {0.02, -0.03, 0.020, -0.015}
        };
        double[][] shrunk = volModel.shrinkageCorrelation(returns, 0.25);
        assertThat(shrunk[0][0]).isEqualTo(1.0);
        assertThat(shrunk[1][1]).isEqualTo(1.0);
        assertThat(shrunk[0][1]).isBetween(0.0, 1.0);
    }

    @Test
    void kupiecAndChristoffersenPassWhenBreachesMatchConfidenceLevel() {
        var backtester = new VarBacktester();
        // 100 days at 99% VaR -> 1 breach is expected
        double[] losses = new double[100];
        for (int i = 0; i < 100; i++) {
            losses[i] = (i == 50) ? 120.0 : 50.0;
        }
        var res = backtester.backtest(losses, 100.0, 0.99);
        assertThat(res.breachCount()).isEqualTo(1);
        assertThat(res.kupiecPassed()).isTrue();
        assertThat(res.christoffersenPassed()).isTrue();
    }
}
