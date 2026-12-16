package com.finops.platform.risk;

import org.springframework.stereotype.Component;

/**
 * Models time-varying volatility (EWMA) and regularized correlation matrices (shrinkage toward identity).
 */
@Component
public class VolatilityAndCorrelationModel {

    public static final double DEFAULT_EWMA_LAMBDA = 0.94;

    public double ewmaVolatility(double[] returns, double lambda) {
        if (returns == null || returns.length < 2) {
            throw new IllegalArgumentException("At least 2 return observations are required for EWMA");
        }
        if (lambda <= 0.0 || lambda >= 1.0) {
            throw new IllegalArgumentException("EWMA lambda must be in (0, 1)");
        }
        double variance = returns[0] * returns[0];
        for (int i = 1; i < returns.length; i++) {
            variance = lambda * variance + (1.0 - lambda) * returns[i] * returns[i];
        }
        return Math.sqrt(variance);
    }

    /**
     * GARCH(1,1) conditional volatility: sigma_t^2 = omega + alpha * r_{t-1}^2 + beta * sigma_{t-1}^2.
     */
    public double garch11Volatility(double[] returns, double omega, double alpha, double beta) {
        if (returns == null || returns.length < 2) {
            throw new IllegalArgumentException("At least 2 return observations are required for GARCH(1,1)");
        }
        if (omega <= 0.0 || alpha < 0.0 || beta < 0.0 || (alpha + beta) >= 1.0) {
            throw new IllegalArgumentException("GARCH(1,1) requires omega > 0, alpha >= 0, beta >= 0, alpha + beta < 1");
        }
        double variance = omega / (1.0 - alpha - beta);
        for (double r : returns) {
            variance = omega + alpha * r * r + beta * variance;
        }
        return Math.sqrt(variance);
    }

    /**
     * Estimates data-driven Ledoit-Wolf shrinkage intensity toward the identity correlation matrix.
     */
    public double estimateShrinkageAlpha(double[][] assetReturns) {
        int m = assetReturns.length;
        int n = assetReturns[0].length;
        if (n < 3) {
            return 1.0;
        }
        double[][] stdReturns = standardize(assetReturns);
        double[][] sampleCorr = sampleCorrelationFromStandardized(stdReturns);

        double piSum = 0.0;
        double gammaSum = 0.0;
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < m; j++) {
                double target = (i == j) ? 1.0 : 0.0;
                double diff = sampleCorr[i][j] - target;
                gammaSum += diff * diff;
                if (i != j) {
                    double meanProd = sampleCorr[i][j];
                    double varProd = 0.0;
                    for (int k = 0; k < n; k++) {
                        double d = stdReturns[i][k] * stdReturns[j][k] - meanProd;
                        varProd += d * d;
                    }
                    piSum += varProd / n;
                }
            }
        }
        if (gammaSum <= 1e-12) {
            return 0.0;
        }
        double kappa = (piSum / n) / gammaSum;
        return Math.max(0.0, Math.min(1.0, kappa));
    }

    public double[][] autoShrinkageCorrelation(double[][] assetReturns) {
        double alpha = estimateShrinkageAlpha(assetReturns);
        return shrinkageCorrelation(assetReturns, alpha);
    }

    private static double[][] standardize(double[][] assetReturns) {
        int m = assetReturns.length;
        int n = assetReturns[0].length;
        double[][] out = new double[m][n];
        for (int i = 0; i < m; i++) {
            double mean = 0.0;
            for (double v : assetReturns[i]) mean += v;
            mean /= n;
            double sq = 0.0;
            for (double v : assetReturns[i]) sq += (v - mean) * (v - mean);
            double std = Math.sqrt(sq / Math.max(1, n - 1));
            for (int k = 0; k < n; k++) {
                out[i][k] = std > 0.0 ? (assetReturns[i][k] - mean) / std : 0.0;
            }
        }
        return out;
    }

    private static double[][] sampleCorrelationFromStandardized(double[][] std) {
        int m = std.length;
        int n = std[0].length;
        double[][] r = new double[m][m];
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < m; j++) {
                if (i == j) {
                    r[i][j] = 1.0;
                } else {
                    double sum = 0.0;
                    for (int k = 0; k < n; k++) sum += std[i][k] * std[j][k];
                    r[i][j] = sum / Math.max(1, n - 1);
                }
            }
        }
        return r;
    }

    /**
     * Computes sample correlation matrix shrunk toward identity: (1 - alpha) * R + alpha * I.
     */
    public double[][] shrinkageCorrelation(double[][] assetReturns, double alpha) {
        if (assetReturns == null || assetReturns.length == 0) {
            throw new IllegalArgumentException("assetReturns must not be empty");
        }
        if (alpha < 0.0 || alpha > 1.0) {
            throw new IllegalArgumentException("Shrinkage alpha must be in [0, 1]");
        }
        int m = assetReturns.length;
        int n = assetReturns[0].length;
        double[] means = new double[m];
        double[] stds = new double[m];

        for (int i = 0; i < m; i++) {
            double sum = 0.0;
            for (double v : assetReturns[i]) {
                sum += v;
            }
            means[i] = sum / n;
            double sq = 0.0;
            for (double v : assetReturns[i]) {
                double d = v - means[i];
                sq += d * d;
            }
            stds[i] = Math.sqrt(sq / Math.max(1, n - 1));
        }

        double[][] shrunk = new double[m][m];
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < m; j++) {
                if (i == j) {
                    shrunk[i][j] = 1.0;
                } else if (stds[i] == 0.0 || stds[j] == 0.0) {
                    shrunk[i][j] = 0.0;
                } else {
                    double cov = 0.0;
                    for (int k = 0; k < n; k++) {
                        cov += (assetReturns[i][k] - means[i]) * (assetReturns[j][k] - means[j]);
                    }
                    double corr = (cov / Math.max(1, n - 1)) / (stds[i] * stds[j]);
                    shrunk[i][j] = (1.0 - alpha) * corr;
                }
            }
        }
        return shrunk;
    }
}
