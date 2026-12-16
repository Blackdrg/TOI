package com.finops.platform.reconciliation;

import com.finops.platform.common.DecimalRules;
import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Computes daily settlement fail penalties and financing costs under configured market rules.
 */
@Component
public class FailPenaltyCalculator {

    private final PenaltyConfigProperties config;

    public FailPenaltyCalculator() {
        this.config = new PenaltyConfigProperties();
    }

    @Autowired
    public FailPenaltyCalculator(PenaltyConfigProperties config) {
        this.config = config;
    }

    public PenaltyBreakdown calculate(BigDecimal notional, String currency, int failDays) {
        DecimalRules.requirePresent(notional, "notional");
        DecimalRules.requirePresent(currency, "currency");
        if (failDays <= 0) {
            BigDecimal zero = BigDecimal.ZERO.setScale(DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING);
            return new PenaltyBreakdown(zero, zero);
        }

        var rule = config.getPenaltyRules().getOrDefault(currency, defaultFallback(currency));

        BigDecimal days = BigDecimal.valueOf(failDays);
        BigDecimal penalty = notional.multiply(rule.getDailyPenaltyRate(), DecimalRules.CALC_CONTEXT)
                .multiply(days, DecimalRules.CALC_CONTEXT);
        BigDecimal financing = notional.multiply(rule.getAnnualFinancingRate(), DecimalRules.CALC_CONTEXT)
                .multiply(days, DecimalRules.CALC_CONTEXT)
                .divide(BigDecimal.valueOf(rule.getDayCountBasis()), DecimalRules.CALC_CONTEXT);

        return new PenaltyBreakdown(
                DecimalRules.scaleMoney(penalty, DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "penalty"),
                DecimalRules.scaleMoney(financing, DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "financingCost"));
    }

    private static PenaltyConfigProperties.MarketRule defaultFallback(String currency) {
        var r = new PenaltyConfigProperties.MarketRule();
        switch (currency) {
            case "USD" -> {
                r.setDailyPenaltyRate(new BigDecimal("0.0000"));
                r.setAnnualFinancingRate(new BigDecimal("0.0550"));
                r.setDayCountBasis(360);
            }
            case "EUR" -> {
                r.setDailyPenaltyRate(new BigDecimal("0.0001"));
                r.setAnnualFinancingRate(new BigDecimal("0.0400"));
                r.setDayCountBasis(360);
            }
            case "INR" -> {
                r.setDailyPenaltyRate(new BigDecimal("0.0005"));
                r.setAnnualFinancingRate(new BigDecimal("0.0650"));
                r.setDayCountBasis(365);
            }
            default -> {
                r.setDailyPenaltyRate(new BigDecimal("0.0001"));
                r.setAnnualFinancingRate(new BigDecimal("0.0500"));
                r.setDayCountBasis(360);
            }
        }
        return r;
    }

    public record PenaltyBreakdown(BigDecimal estimatedPenalty, BigDecimal financingCost) {
    }
}
