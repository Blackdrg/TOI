package com.finops.platform.surveillance;

import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Computes statistical baselines (mean, std, z-score) per trader, account, and security.
 */
@Component
public class StatisticalBaseline {

    public BaselineStats compute(List<Double> history) {
        if (history == null || history.isEmpty()) {
            return new BaselineStats(0.0, 0.0);
        }
        double mean = history.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        if (history.size() < 2) {
            return new BaselineStats(mean, 0.0);
        }
        double sq = history.stream().mapToDouble(v -> (v - mean) * (v - mean)).sum();
        double std = Math.sqrt(sq / (history.size() - 1));
        return new BaselineStats(mean, std);
    }

    public double zScore(double observed, BaselineStats baseline) {
        if (baseline.stdDev() <= 0.0) {
            return 0.0;
        }
        return (observed - baseline.mean()) / baseline.stdDev();
    }

    public record BaselineStats(double mean, double stdDev) {
    }
}
