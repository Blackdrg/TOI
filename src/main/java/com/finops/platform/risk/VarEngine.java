package com.finops.platform.risk;

import java.util.Arrays;
import java.util.SplittableRandom;
import org.springframework.stereotype.Component;

/**
 * Computes Value at Risk (VaR) and Expected Shortfall (ES) via Historical, Parametric, and Monte Carlo methods.
 * Losses are reported as positive numbers.
 */
@Component
public class VarEngine {

    public VarResult historical(double portfolioValue, double[] historicalReturns, double confidenceLevel, int horizonDays) {
        validate(portfolioValue, confidenceLevel, horizonDays);
        if (historicalReturns == null || historicalReturns.length < 10) {
            throw new IllegalArgumentException("At least 10 historical return observations are required");
        }
        double scale = Math.sqrt(horizonDays);
        double[] losses = Arrays.stream(historicalReturns)
                .map(r -> -r * scale * portfolioValue)
                .sorted()
                .toArray();
        return tailMetricsFromSortedLosses(losses, confidenceLevel);
    }

    public VarResult parametric(double portfolioValue, double dailyVol, double confidenceLevel, int horizonDays) {
        validate(portfolioValue, confidenceLevel, horizonDays);
        double z = inverseNormalCdf(confidenceLevel);
        double horizonVol = dailyVol * Math.sqrt(horizonDays) * portfolioValue;
        double var = z * horizonVol;
        double pdfZ = Math.exp(-0.5 * z * z) / Math.sqrt(2.0 * Math.PI);
        double es = horizonVol * (pdfZ / (1.0 - confidenceLevel));
        return new VarResult(Math.max(0.0, var), Math.max(0.0, es));
    }

    public VarResult monteCarlo(
            double portfolioValue,
            double dailyVol,
            double confidenceLevel,
            int horizonDays,
            long seed,
            int numPaths) {
        validate(portfolioValue, confidenceLevel, horizonDays);
        if (numPaths < 100) {
            throw new IllegalArgumentException("numPaths must be >= 100");
        }
        SplittableRandom rng = new SplittableRandom(seed);
        double horizonVol = dailyVol * Math.sqrt(horizonDays);
        double[] losses = new double[numPaths];
        for (int i = 0; i < numPaths; i += 2) {
            double u1 = Math.max(1e-12, rng.nextDouble());
            double u2 = rng.nextDouble();
            double mag = Math.sqrt(-2.0 * Math.log(u1));
            double z1 = mag * Math.cos(2.0 * Math.PI * u2);
            double z2 = mag * Math.sin(2.0 * Math.PI * u2);
            losses[i] = -z1 * horizonVol * portfolioValue;
            if (i + 1 < numPaths) {
                losses[i + 1] = -z2 * horizonVol * portfolioValue;
            }
        }
        Arrays.sort(losses);
        return tailMetricsFromSortedLosses(losses, confidenceLevel);
    }

    /**
     * Correlated multi-asset Monte Carlo VaR and Expected Shortfall via Cholesky decomposition of correlation matrix.
     */
    public VarResult correlatedMonteCarlo(
            double[] positionValues,
            double[] dailyVols,
            double[][] corrMatrix,
            double confidenceLevel,
            int horizonDays,
            long seed,
            int numPaths) {
        int m = positionValues.length;
        if (m == 0 || dailyVols.length != m || corrMatrix.length != m || numPaths < 100 || horizonDays < 1) {
            throw new IllegalArgumentException("Invalid multi-asset Monte Carlo inputs");
        }
        double[][] L = cholesky(corrMatrix);
        double sqrtH = Math.sqrt(horizonDays);
        SplittableRandom rng = new SplittableRandom(seed);
        double[] losses = new double[numPaths];
        double[] zIndep = new double[m];

        for (int p = 0; p < numPaths; p++) {
            for (int i = 0; i < m; i++) {
                double u1 = Math.max(1e-12, rng.nextDouble());
                double u2 = rng.nextDouble();
                zIndep[i] = Math.sqrt(-2.0 * Math.log(u1)) * Math.cos(2.0 * Math.PI * u2);
            }
            double pathLoss = 0.0;
            for (int i = 0; i < m; i++) {
                double corrZ = 0.0;
                for (int j = 0; j <= i; j++) {
                    corrZ += L[i][j] * zIndep[j];
                }
                pathLoss -= positionValues[i] * dailyVols[i] * sqrtH * corrZ;
            }
            losses[p] = pathLoss;
        }
        Arrays.sort(losses);
        return tailMetricsFromSortedLosses(losses, confidenceLevel);
    }

    /**
     * Computes per-asset Component VaR such that sum(componentVar) == portfolio parametric VaR.
     */
    public double[] componentVar(
            double[] positionValues,
            double[] dailyVols,
            double[][] corrMatrix,
            double confidenceLevel) {
        int m = positionValues.length;
        double z = inverseNormalCdf(confidenceLevel);
        double[] covTimesW = new double[m];
        double portVariance = 0.0;
        for (int i = 0; i < m; i++) {
            double rowSum = 0.0;
            for (int j = 0; j < m; j++) {
                rowSum += corrMatrix[i][j] * dailyVols[i] * dailyVols[j] * positionValues[j];
            }
            covTimesW[i] = rowSum;
            portVariance += positionValues[i] * rowSum;
        }
        double portVol = Math.sqrt(Math.max(0.0, portVariance));
        double[] compVar = new double[m];
        if (portVol <= 0.0) {
            return compVar;
        }
        for (int i = 0; i < m; i++) {
            compVar[i] = z * (positionValues[i] * covTimesW[i]) / portVol;
        }
        return compVar;
    }

    /**
     * Liquidity-Adjusted VaR (LVaR): base VaR + exogenous liquidation cost sum(0.5 * |V_i| * spread_i).
     */
    public double liquidityAdjustedVar(double baseVar, double[] positionValues, double[] bidAskSpreads) {
        if (positionValues.length != bidAskSpreads.length) {
            throw new IllegalArgumentException("positionValues and bidAskSpreads length mismatch");
        }
        double liqCost = 0.0;
        for (int i = 0; i < positionValues.length; i++) {
            liqCost += 0.5 * Math.abs(positionValues[i]) * Math.max(0.0, bidAskSpreads[i]);
        }
        return baseVar + liqCost;
    }

    public static double[][] cholesky(double[][] matrix) {
        int n = matrix.length;
        double[][] l = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j <= i; j++) {
                double sum = 0.0;
                for (int k = 0; k < j; k++) {
                    sum += l[i][k] * l[j][k];
                }
                if (i == j) {
                    double diag = matrix[i][i] - sum;
                    if (diag <= 0.0) {
                        throw new IllegalArgumentException("Correlation matrix is not positive definite at index " + i);
                    }
                    l[i][j] = Math.sqrt(diag);
                } else {
                    l[i][j] = (matrix[i][j] - sum) / l[j][j];
                }
            }
        }
        return l;
    }

    private static VarResult tailMetricsFromSortedLosses(double[] sortedLossesAsc, double confidenceLevel) {
        int n = sortedLossesAsc.length;
        int varIndex = Math.min(n - 1, Math.max(0, (int) Math.ceil(confidenceLevel * n) - 1));
        double var = Math.max(0.0, sortedLossesAsc[varIndex]);
        double tailSum = 0.0;
        int tailCount = 0;
        for (int i = varIndex; i < n; i++) {
            tailSum += sortedLossesAsc[i];
            tailCount++;
        }
        double es = tailCount > 0 ? Math.max(var, tailSum / tailCount) : var;
        return new VarResult(var, es);
    }

    private static void validate(double portfolioValue, double confidenceLevel, int horizonDays) {
        if (portfolioValue <= 0 || confidenceLevel <= 0.5 || confidenceLevel >= 1.0 || horizonDays < 1) {
            throw new IllegalArgumentException("Invalid VaR parameters");
        }
    }

    /**
     * Rational approximation (Beasley-Springer-Moro / Acklam) for standard normal quantile.
     */
    private static double inverseNormalCdf(double p) {
        double a1 = -3.969683028665376e+01, a2 = 2.209460984245205e+02, a3 = -2.759285104469687e+02;
        double a4 = 1.383577518672690e+02, a5 = -3.066479806614716e+01, a6 = 2.506628277459239e+00;
        double b1 = -5.447609879822406e+01, b2 = 1.615858368580409e+02, b3 = -1.556989798598866e+02;
        double b4 = 6.680131188771972e+01, b5 = -1.328068155288572e+01;
        double c1 = -7.784894002430293e-03, c2 = -3.223964580411365e-01, c3 = -2.400758277161838e+00;
        double c4 = -2.549732539343734e+00, c5 = 4.374664141464968e+00, c6 = 2.938163982698783e+00;
        double d1 = 7.784695709041462e-03, d2 = 3.224671290700398e-01, d3 = 2.445134137142996e+00, d4 = 3.754408661907416e+00;

        double pLow = 0.02425;
        double pHigh = 1.0 - pLow;
        if (p < pLow) {
            double q = Math.sqrt(-2.0 * Math.log(p));
            return (((((c1 * q + c2) * q + c3) * q + c4) * q + c5) * q + c6)
                    / ((((d1 * q + d2) * q + d3) * q + d4) * q + 1.0);
        } else if (p <= pHigh) {
            double q = p - 0.5;
            double r = q * q;
            return (((((a1 * r + a2) * r + a3) * r + a4) * r + a5) * r + a6) * q
                    / (((((b1 * r + b2) * r + b3) * r + b4) * r + b5) * r + 1.0);
        } else {
            double q = Math.sqrt(-2.0 * Math.log(1.0 - p));
            return -(((((c1 * q + c2) * q + c3) * q + c4) * q + c5) * q + c6)
                    / ((((d1 * q + d2) * q + d3) * q + d4) * q + 1.0);
        }
    }

    public record VarResult(double var, double expectedShortfall) {
    }
}
