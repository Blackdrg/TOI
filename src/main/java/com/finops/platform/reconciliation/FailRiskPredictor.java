package com.finops.platform.reconciliation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Self-contained logistic regression model predicting settlement fail probability with human-readable reasons.
 * Supports fitting weights on labelled historical records in the firm's own environment.
 */
@Component
public class FailRiskPredictor {

    private double intercept = -2.2;
    private double[] weights = {1.8, 1.4, 1.2, 0.9, 1.1};
    private static final String[] FEATURE_NAMES = {
            "Unmatched or broken trade",
            "Missing/invalid settlement instruction",
            "Large notional (>1M)",
            "Short time to settlement (<=1 day)",
            "Historical counterparty fail rate"
    };

    public Prediction predict(FailFeatures features) {
        double[] x = features.toVector();
        double z = intercept;
        List<FeatureContribution> contributions = new ArrayList<>();
        for (int i = 0; i < x.length; i++) {
            double contrib = weights[i] * x[i];
            z += contrib;
            if (contrib > 0.0) {
                contributions.add(new FeatureContribution(FEATURE_NAMES[i], contrib));
            }
        }
        double probability = 1.0 / (1.0 + Math.exp(-z));
        List<String> reasons = contributions.stream()
                .sorted(Comparator.comparingDouble(FeatureContribution::contribution).reversed())
                .limit(3)
                .map(c -> String.format("%s (+%.2f)", c.name(), c.contribution()))
                .toList();
        if (reasons.isEmpty()) {
            reasons = List.of("No elevated fail-risk factors");
        }
        return new Prediction(probability, reasons);
    }

    /**
     * Trains logistic regression weights using batch gradient descent on labelled history.
     */
    public synchronized void fit(List<FailFeatures> samples, List<Boolean> failedLabels, double learningRate, int epochs) {
        if (samples.size() != failedLabels.size() || samples.isEmpty()) {
            throw new IllegalArgumentException("Samples and labels must be non-empty and equal length");
        }
        int n = samples.size();
        int d = weights.length;
        for (int epoch = 0; epoch < epochs; epoch++) {
            double gradIntercept = 0.0;
            double[] gradW = new double[d];
            for (int i = 0; i < n; i++) {
                double[] x = samples.get(i).toVector();
                double z = intercept;
                for (int j = 0; j < d; j++) {
                    z += weights[j] * x[j];
                }
                double pred = 1.0 / (1.0 + Math.exp(-z));
                double err = pred - (failedLabels.get(i) ? 1.0 : 0.0);
                gradIntercept += err;
                for (int j = 0; j < d; j++) {
                    gradW[j] += err * x[j];
                }
            }
            intercept -= learningRate * (gradIntercept / n);
            for (int j = 0; j < d; j++) {
                weights[j] -= learningRate * (gradW[j] / n);
            }
        }
    }

    public synchronized double getInterceptSnapshot() {
        return intercept;
    }

    public synchronized double[] getWeightsSnapshot() {
        return weights.clone();
    }

    public synchronized void loadWeights(double intercept, double[] newWeights) {
        if (newWeights == null || newWeights.length != this.weights.length) {
            throw new IllegalArgumentException("Expected " + this.weights.length + " weights");
        }
        this.intercept = intercept;
        this.weights = newWeights.clone();
    }

    public record FailFeatures(
            boolean hasBreak,
            boolean missingSsi,
            boolean largeNotional,
            boolean nearSettlement,
            double counterpartyFailRate) {

        double[] toVector() {
            return new double[]{
                    hasBreak ? 1.0 : 0.0,
                    missingSsi ? 1.0 : 0.0,
                    largeNotional ? 1.0 : 0.0,
                    nearSettlement ? 1.0 : 0.0,
                    counterpartyFailRate
            };
        }
    }

    private record FeatureContribution(String name, double contribution) {
    }

    public record Prediction(double probability, List<String> reasons) {
    }
}
