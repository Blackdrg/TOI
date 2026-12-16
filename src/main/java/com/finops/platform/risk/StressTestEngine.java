package com.finops.platform.risk;

import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Runs historical stress scenarios (2008 GFC, March 2020 COVID) and custom shocks including liquidity & counterparty stress.
 */
@Component
public class StressTestEngine {

    public static final List<StressScenario> STANDARD_SCENARIOS = List.of(
            new StressScenario("GFC_2008", -0.45, 0.15, 0.05),
            new StressScenario("COVID_MAR_2020", -0.34, 0.10, 0.03),
            new StressScenario("LIQUIDITY_CRUNCH", -0.15, 0.25, 0.04),
            new StressScenario("COUNTERPARTY_DEFAULT", -0.10, 0.05, 0.20)
    );

    public StressResult runScenario(double grossExposure, double netExposure, StressScenario scenario) {
        double marketLoss = Math.abs(netExposure) * Math.max(0.0, -scenario.equityShockPct());
        double liquidityHaircut = grossExposure * scenario.liquidityHaircutPct();
        double counterpartyLoss = grossExposure * scenario.counterpartyDefaultHaircutPct();
        double totalStressLoss = marketLoss + liquidityHaircut + counterpartyLoss;
        return new StressResult(scenario.name(), marketLoss, liquidityHaircut, counterpartyLoss, totalStressLoss);
    }

    public List<StressResult> runStandardSuite(double grossExposure, double netExposure) {
        return STANDARD_SCENARIOS.stream()
                .map(s -> runScenario(grossExposure, netExposure, s))
                .toList();
    }

    public record StressScenario(
            String name,
            double equityShockPct,
            double liquidityHaircutPct,
            double counterpartyDefaultHaircutPct) {
    }

    public record StressResult(
            String scenarioName,
            double marketLoss,
            double liquidityHaircut,
            double counterpartyLoss,
            double totalStressLoss) {
    }
}
