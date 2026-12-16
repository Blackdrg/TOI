package com.finops.platform.risk;

import org.springframework.stereotype.Component;

/**
 * Option valuation using Black-Scholes (with analytical Greeks) and Cox-Ross-Rubinstein (CRR) binomial trees.
 */
@Component
public class OptionPricingModel {

    public enum OptionType {
        CALL,
        PUT
    }

    public OptionValuation blackScholes(
            OptionType type, double spot, double strike, double timeYears, double rate, double vol) {
        if (spot <= 0 || strike <= 0 || timeYears < 0 || vol <= 0) {
            throw new IllegalArgumentException("Spot, strike, and vol must be positive; timeYears >= 0");
        }
        if (timeYears == 0.0) {
            double intrinsic = payoff(type, spot, strike);
            double delta = type == OptionType.CALL
                    ? (spot > strike ? 1.0 : 0.0)
                    : (spot < strike ? -1.0 : 0.0);
            return new OptionValuation(intrinsic, delta, 0.0, 0.0, 0.0, 0.0);
        }
        double sqrtT = Math.sqrt(timeYears);
        double d1 = (Math.log(spot / strike) + (rate + 0.5 * vol * vol) * timeYears) / (vol * sqrtT);
        double d2 = d1 - vol * sqrtT;
        double disc = Math.exp(-rate * timeYears);
        double pdfD1 = normalPdf(d1);

        double price;
        double delta;
        double theta;
        double rho;

        if (type == OptionType.CALL) {
            price = spot * normalCdf(d1) - strike * disc * normalCdf(d2);
            delta = normalCdf(d1);
            theta = -(spot * pdfD1 * vol) / (2.0 * sqrtT) - rate * strike * disc * normalCdf(d2);
            rho = strike * timeYears * disc * normalCdf(d2);
        } else {
            price = strike * disc * normalCdf(-d2) - spot * normalCdf(-d1);
            delta = normalCdf(d1) - 1.0;
            theta = -(spot * pdfD1 * vol) / (2.0 * sqrtT) + rate * strike * disc * normalCdf(-d2);
            rho = -strike * timeYears * disc * normalCdf(-d2);
        }

        double gamma = pdfD1 / (spot * vol * sqrtT);
        double vega = spot * pdfD1 * sqrtT;

        return new OptionValuation(price, delta, gamma, vega, theta, rho);
    }

    /**
     * Solves Black-Scholes implied volatility using Newton-Raphson with bisection fallback.
     */
    public double impliedVolatility(
            OptionType type, double marketPrice, double spot, double strike, double timeYears, double rate) {
        if (marketPrice <= 0 || timeYears <= 0 || spot <= 0 || strike <= 0) {
            throw new IllegalArgumentException("Invalid inputs for implied volatility");
        }
        double discStrike = strike * Math.exp(-rate * timeYears);
        double lowerBound = type == OptionType.CALL
                ? Math.max(0.0, spot - discStrike)
                : Math.max(0.0, discStrike - spot);
        if (marketPrice < lowerBound - 1e-9) {
            throw new IllegalArgumentException("Market price violates no-arbitrage lower bound");
        }

        double low = 1e-6;
        double high = 5.0;
        double vol = 0.25;

        for (int iter = 0; iter < 100; iter++) {
            OptionValuation val = blackScholes(type, spot, strike, timeYears, rate, vol);
            double diff = val.price() - marketPrice;
            if (Math.abs(diff) < 1e-7) {
                return vol;
            }
            if (diff < 0) {
                low = vol;
            } else {
                high = vol;
            }
            if (val.vega() > 1e-8) {
                double candidate = vol - diff / val.vega();
                vol = (candidate > low && candidate < high) ? candidate : 0.5 * (low + high);
            } else {
                vol = 0.5 * (low + high);
            }
        }
        return vol;
    }

    public double binomialCrr(
            OptionType type,
            double spot,
            double strike,
            double timeYears,
            double rate,
            double vol,
            int steps,
            boolean american) {
        if (steps < 1) {
            throw new IllegalArgumentException("steps must be >= 1");
        }
        double dt = timeYears / steps;
        double u = Math.exp(vol * Math.sqrt(dt));
        double d = 1.0 / u;
        double p = (Math.exp(rate * dt) - d) / (u - d);
        double disc = Math.exp(-rate * dt);

        double[] values = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double s = spot * Math.pow(u, steps - i) * Math.pow(d, i);
            values[i] = payoff(type, s, strike);
        }
        for (int step = steps - 1; step >= 0; step--) {
            for (int i = 0; i <= step; i++) {
                double continuation = disc * (p * values[i] + (1.0 - p) * values[i + 1]);
                if (american) {
                    double s = spot * Math.pow(u, step - i) * Math.pow(d, i);
                    values[i] = Math.max(continuation, payoff(type, s, strike));
                } else {
                    values[i] = continuation;
                }
            }
        }
        return values[0];
    }

    private static double payoff(OptionType type, double spot, double strike) {
        return type == OptionType.CALL ? Math.max(0.0, spot - strike) : Math.max(0.0, strike - spot);
    }

    private static double normalPdf(double x) {
        return Math.exp(-0.5 * x * x) / Math.sqrt(2.0 * Math.PI);
    }

    /**
     * Abramowitz & Stegun 7.1.26 standard normal CDF approximation (error < 7.5e-8).
     */
    private static double normalCdf(double x) {
        double sign = x < 0 ? -1.0 : 1.0;
        double absX = Math.abs(x) / Math.sqrt(2.0);
        double t = 1.0 / (1.0 + 0.3275911 * absX);
        double y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t
                - 0.284496736) * t + 0.254829592) * t * Math.exp(-absX * absX);
        return 0.5 * (1.0 + sign * y);
    }

    public record OptionValuation(double price, double delta, double gamma, double vega, double theta, double rho) {
    }
}
