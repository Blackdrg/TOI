package com.finops.platform.execution;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Generates child-order schedules for TWAP, VWAP, POV (participation rate), and Almgren-Chriss.
 */
@Component
public class ExecutionAlgorithmEngine {

    public List<Double> twapSchedule(double totalQty, int numSlices) {
        if (numSlices < 1 || totalQty <= 0) {
            throw new IllegalArgumentException("totalQty and numSlices must be positive");
        }
        double slice = totalQty / numSlices;
        List<Double> schedule = new ArrayList<>(numSlices);
        for (int i = 0; i < numSlices; i++) {
            schedule.add(slice);
        }
        return schedule;
    }

    public List<Double> vwapSchedule(double totalQty, double[] volumeProfileWeights) {
        if (volumeProfileWeights == null || volumeProfileWeights.length == 0 || totalQty <= 0) {
            throw new IllegalArgumentException("volumeProfileWeights and totalQty must be positive");
        }
        double sumWeights = 0.0;
        for (double w : volumeProfileWeights) {
            if (w < 0) {
                throw new IllegalArgumentException("Volume weights must be non-negative");
            }
            sumWeights += w;
        }
        if (sumWeights <= 0.0) {
            throw new IllegalArgumentException("Sum of volume weights must be positive");
        }
        List<Double> schedule = new ArrayList<>(volumeProfileWeights.length);
        for (double w : volumeProfileWeights) {
            schedule.add(totalQty * (w / sumWeights));
        }
        return schedule;
    }

    public List<Double> povSchedule(double totalQty, double[] expectedBucketVolumes, double participationRate) {
        if (participationRate <= 0 || participationRate > 1.0) {
            throw new IllegalArgumentException("participationRate must be in (0, 1]");
        }
        double remaining = totalQty;
        List<Double> schedule = new ArrayList<>(expectedBucketVolumes.length);
        for (double vol : expectedBucketVolumes) {
            double slice = Math.min(remaining, Math.max(0.0, vol * participationRate));
            schedule.add(slice);
            remaining -= slice;
        }
        return schedule;
    }

    /**
     * Almgren-Chriss trajectory: remaining quantity x(t) = X * sinh(kappa * (T - t)) / sinh(kappa * T).
     * Returns per-interval trade quantities x(t_{i-1}) - x(t_i).
     */
    public List<Double> almgrenChrissSchedule(double totalQty, double horizonT, double kappa, int numSlices) {
        if (totalQty <= 0 || horizonT <= 0 || kappa <= 0 || numSlices < 1) {
            throw new IllegalArgumentException("totalQty, horizonT, kappa, and numSlices must be positive");
        }
        double denom = Math.sinh(kappa * horizonT);
        double dt = horizonT / numSlices;
        List<Double> slices = new ArrayList<>(numSlices);
        double prevRemaining = totalQty;
        for (int i = 1; i <= numSlices; i++) {
            double t = i * dt;
            double remaining = (i == numSlices) ? 0.0 : totalQty * Math.sinh(kappa * (horizonT - t)) / denom;
            slices.add(prevRemaining - remaining);
            prevRemaining = remaining;
        }
        return slices;
    }
}
