package com.finops.platform.risk;

import org.springframework.stereotype.Component;

/**
 * VaR backtesting using Kupiec Proportion of Failures (POF) and Christoffersen Independence / Conditional Coverage tests.
 */
@Component
public class VarBacktester {

    // 95% chi-square critical values: df=1 -> 3.8415, df=2 -> 5.9915
    private static final double CHI2_DF1_95 = 3.8415;
    private static final double CHI2_DF2_95 = 5.9915;

    public BacktestResult backtest(double[] realizedLosses, double varForecast, double confidenceLevel) {
        if (realizedLosses == null || realizedLosses.length < 20) {
            throw new IllegalArgumentException("At least 20 observations required for VaR backtesting");
        }
        int n = realizedLosses.length;
        boolean[] breaches = new boolean[n];
        int x = 0;
        for (int i = 0; i < n; i++) {
            breaches[i] = realizedLosses[i] > varForecast;
            if (breaches[i]) {
                x++;
            }
        }

        double p = 1.0 - confidenceLevel;
        double pHat = (double) x / n;

        // Kupiec LR_pof
        double lrPof = kupiecLr(n, x, p, pHat);

        // Christoffersen transition counts
        int n00 = 0, n01 = 0, n10 = 0, n11 = 0;
        for (int i = 1; i < n; i++) {
            if (!breaches[i - 1] && !breaches[i]) n00++;
            else if (!breaches[i - 1] && breaches[i]) n01++;
            else if (breaches[i - 1] && !breaches[i]) n10++;
            else n11++;
        }

        double lrInd = christoffersenIndLr(n00, n01, n10, n11);
        double lrCc = lrPof + lrInd;

        boolean kupiecPass = lrPof <= CHI2_DF1_95;
        boolean christoffersenPass = lrCc <= CHI2_DF2_95;

        return new BacktestResult(n, x, pHat, lrPof, lrInd, lrCc, kupiecPass, christoffersenPass);
    }

    private static double kupiecLr(int n, int x, double p, double pHat) {
        double eps = 1e-12;
        double pSafe = Math.min(1.0 - eps, Math.max(eps, p));
        double logL0 = (n - x) * Math.log(1.0 - pSafe) + x * Math.log(pSafe);
        double pHatSafe = Math.min(1.0 - eps, Math.max(eps, pHat));
        double logL1 = (x == 0 ? 0.0 : x * Math.log(pHatSafe))
                + (x == n ? 0.0 : (n - x) * Math.log(1.0 - pHatSafe));
        return Math.max(0.0, -2.0 * (logL0 - logL1));
    }

    private static double christoffersenIndLr(int n00, int n01, int n10, int n11) {
        int n0 = n00 + n01;
        int n1 = n10 + n11;
        int total = n0 + n1;
        if (total == 0 || n0 == 0 || n1 == 0) {
            return 0.0;
        }
        double eps = 1e-12;
        double pi = Math.min(1.0 - eps, Math.max(eps, (double) (n01 + n11) / total));
        double pi0 = Math.min(1.0 - eps, Math.max(eps, (double) n01 / n0));
        double pi1 = Math.min(1.0 - eps, Math.max(eps, (double) n11 / n1));

        double logLNull = (n00 + n10) * Math.log(1.0 - pi) + (n01 + n11) * Math.log(pi);
        double logLAlt = (n00 > 0 ? n00 * Math.log(1.0 - pi0) : 0.0)
                + (n01 > 0 ? n01 * Math.log(pi0) : 0.0)
                + (n10 > 0 ? n10 * Math.log(1.0 - pi1) : 0.0)
                + (n11 > 0 ? n11 * Math.log(pi1) : 0.0);
        return Math.max(0.0, -2.0 * (logLNull - logLAlt));
    }

    public record BacktestResult(
            int totalObservations,
            int breachCount,
            double breachRate,
            double kupiecLrPof,
            double christoffersenLrInd,
            double christoffersenLrCc,
            boolean kupiecPassed,
            boolean christoffersenPassed) {
    }
}
