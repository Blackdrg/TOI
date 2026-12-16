package com.finops.platform.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class StageDRiskHardeningTest {

    @Test
    void computesGarch11AndDataDrivenLedoitWolfShrinkage() {
        var model = new VolatilityAndCorrelationModel();
        double vol = model.garch11Volatility(
                new double[]{0.01, -0.025, 0.018, -0.03, 0.012},
                0.00001, 0.10, 0.85);
        assertThat(vol).isGreaterThan(0.0);

        assertThatThrownBy(() -> model.garch11Volatility(new double[]{0.01, 0.02}, 0.00001, 0.2, 0.8))
                .isInstanceOf(IllegalArgumentException.class);

        double[][] returns = {
                {0.01, -0.02, 0.015, -0.01, 0.02, -0.015},
                {0.012, -0.018, 0.014, -0.011, 0.019, -0.014}
        };
        double alpha = model.estimateShrinkageAlpha(returns);
        assertThat(alpha).isBetween(0.0, 1.0);
        double[][] shrunk = model.autoShrinkageCorrelation(returns);
        assertThat(shrunk[0][0]).isEqualTo(1.0);
        assertThat(shrunk[0][1]).isBetween(0.0, 1.0);
    }

    @Test
    void computesCorrelatedCholeskyMonteCarloComponentVarAndLiquidityAdjustedVar() {
        var engine = new VarEngine();
        double[] positions = {500_000.0, 500_000.0};
        double[] vols = {0.02, 0.02};

        double[][] posCorr = {{1.0, 0.8}, {0.8, 1.0}};
        double[][] negCorr = {{1.0, -0.8}, {-0.8, 1.0}};

        var varPos = engine.correlatedMonteCarlo(positions, vols, posCorr, 0.99, 1, 777L, 10_000);
        var varNeg = engine.correlatedMonteCarlo(positions, vols, negCorr, 0.99, 1, 777L, 10_000);

        // Positive correlation must yield higher VaR than negative correlation (diversification benefit)
        assertThat(varPos.var()).isGreaterThan(varNeg.var());
        assertThat(varPos.expectedShortfall()).isGreaterThanOrEqualTo(varPos.var());

        // Component VaR sums to portfolio parametric VaR (for 100% correlated identical assets, sum = parametric VaR)
        double[] comp = engine.componentVar(positions, vols, posCorr, 0.99);
        assertThat(comp).hasSize(2);
        assertThat(comp[0] + comp[1]).isCloseTo(varPos.var(), within(2500.0));

        // Liquidity-Adjusted VaR adds 0.5 * |V_i| * spread_i
        double lvar = engine.liquidityAdjustedVar(varPos.var(), positions, new double[]{0.002, 0.004});
        assertThat(lvar).isCloseTo(varPos.var() + 1500.0, within(1e-6));
    }

    @Test
    void solvesImpliedVolatilityAndHandlesOptionAndBacktestEdgeCases() {
        var opt = new OptionPricingModel();

        // Implied vol round-trip
        double targetVol = 0.275;
        var val = opt.blackScholes(OptionPricingModel.OptionType.CALL, 100.0, 105.0, 0.5, 0.04, targetVol);
        double solvedVol = opt.impliedVolatility(OptionPricingModel.OptionType.CALL, val.price(), 100.0, 105.0, 0.5, 0.04);
        assertThat(solvedVol).isCloseTo(targetVol, within(1e-5));

        // T = 0 expiry intrinsic value & r = 0
        var atExpiry = opt.blackScholes(OptionPricingModel.OptionType.PUT, 90.0, 100.0, 0.0, 0.0, 0.20);
        assertThat(atExpiry.price()).isCloseTo(10.0, within(1e-9));
        assertThat(atExpiry.delta()).isEqualTo(-1.0);

        // Arbitrage bound violation rejected
        assertThatThrownBy(() -> opt.impliedVolatility(OptionPricingModel.OptionType.CALL, 1.0, 100.0, 80.0, 1.0, 0.05))
                .isInstanceOf(IllegalArgumentException.class);

        // Backtest edge cases: 0 breaches & clustered breaches
        var backtester = new VarBacktester();
        double[] zeroBreachLosses = new double[50];
        var zeroRes = backtester.backtest(zeroBreachLosses, 100.0, 0.99);
        assertThat(zeroRes.breachCount()).isEqualTo(0);
        assertThat(zeroRes.kupiecPassed()).isTrue();

        // Clustered 10 consecutive breaches out of 50 -> fails both Kupiec and Christoffersen
        double[] clustered = new double[50];
        for (int i = 0; i < 10; i++) clustered[i] = 200.0;
        var clusteredRes = backtester.backtest(clustered, 100.0, 0.99);
        assertThat(clusteredRes.kupiecPassed()).isFalse();
        assertThat(clusteredRes.christoffersenPassed()).isFalse();
    }
}
