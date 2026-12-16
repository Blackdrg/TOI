package com.finops.platform.execution;

import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Square-root market impact model: impact ≈ Y * sigma * sqrt(Q / V),
 * with least-squares fitting of Y from historical own fills.
 */
@Component
public class MarketImpactModel {

    private double fittedY = 0.70;

    public double estimateImpact(double orderSizeQ, double dailyVolumeV, double dailyVolatilitySigma) {
        if (orderSizeQ <= 0 || dailyVolumeV <= 0 || dailyVolatilitySigma < 0) {
            throw new IllegalArgumentException("Invalid market impact inputs");
        }
        return fittedY * dailyVolatilitySigma * Math.sqrt(orderSizeQ / dailyVolumeV);
    }

    /**
     * Fits Y = sum(x_i * y_i) / sum(x_i^2) where x_i = sigma_i * sqrt(Q_i / V_i) and y_i = realizedImpact_i.
     */
    public synchronized double fitFromFills(List<ImpactObservation> observations) {
        if (observations == null || observations.isEmpty()) {
            throw new IllegalArgumentException("Observations must not be empty");
        }
        double num = 0.0;
        double den = 0.0;
        for (ImpactObservation obs : observations) {
            double x = obs.dailyVolatilitySigma() * Math.sqrt(obs.orderSizeQ() / obs.dailyVolumeV());
            num += x * obs.realizedImpact();
            den += x * x;
        }
        if (den <= 0.0) {
            throw new IllegalArgumentException("Degenerate observations for fitting Y");
        }
        this.fittedY = num / den;
        return this.fittedY;
    }

    public double getFittedY() {
        return fittedY;
    }

    public record ImpactObservation(
            double orderSizeQ,
            double dailyVolumeV,
            double dailyVolatilitySigma,
            double realizedImpact) {
    }
}
