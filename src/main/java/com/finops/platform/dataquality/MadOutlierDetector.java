package com.finops.platform.dataquality;

import java.util.Arrays;
import java.util.List;

/**
 * Robust outlier detector using Median Absolute Deviation:
 * z = 0.6745 * (x - median) / MAD
 */
public final class MadOutlierDetector {

    public static final double CONSISTENCY_CONSTANT = 0.6745;
    public static final double DEFAULT_Z_THRESHOLD = 3.5;

    private MadOutlierDetector() {
    }

    public static double computeZScore(double candidate, List<Double> window) {
        if (window == null || window.size() < 3) {
            return 0.0;
        }
        double[] sorted = window.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        double median = median(sorted);
        double[] absDevs = Arrays.stream(sorted).map(v -> Math.abs(v - median)).sorted().toArray();
        double mad = median(absDevs);
        if (mad == 0.0) {
            if (candidate == median) {
                return 0.0;
            }
            // Iglewicz & Hoaglin zero-MAD fallback using Mean Absolute Deviation (1.253314 * meanAD)
            double meanAd = Arrays.stream(sorted).map(v -> Math.abs(v - median)).average().orElse(0.0);
            if (meanAd > 0.0) {
                return (candidate - median) / (1.253314 * meanAd);
            }
            // All historical values are identical; return bounded finite score so DB/JSON never see Infinity
            return candidate > median ? 100.0 : -100.0;
        }
        return CONSISTENCY_CONSTANT * (candidate - median) / mad;
    }

    public static boolean isOutlier(double candidate, List<Double> window, double threshold) {
        return Math.abs(computeZScore(candidate, window)) > threshold;
    }

    private static double median(double[] sorted) {
        int n = sorted.length;
        if (n % 2 == 1) {
            return sorted[n / 2];
        }
        return (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0;
    }
}
