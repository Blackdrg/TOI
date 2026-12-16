package com.finops.platform.reconciliation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "finops.reconciliation")
public class PenaltyConfigProperties {

    private Map<String, MarketRule> penaltyRules = new HashMap<>();

    public Map<String, MarketRule> getPenaltyRules() {
        return penaltyRules;
    }

    public void setPenaltyRules(Map<String, MarketRule> penaltyRules) {
        this.penaltyRules = penaltyRules;
    }

    public static class MarketRule {
        private BigDecimal dailyPenaltyRate = new BigDecimal("0.0001");
        private BigDecimal annualFinancingRate = new BigDecimal("0.0500");
        private int dayCountBasis = 360;
        private String source = "UNVERIFIED";
        private LocalDate effectiveDate = LocalDate.of(2026, 1, 1);

        public BigDecimal getDailyPenaltyRate() {
            return dailyPenaltyRate;
        }

        public void setDailyPenaltyRate(BigDecimal dailyPenaltyRate) {
            this.dailyPenaltyRate = dailyPenaltyRate;
        }

        public BigDecimal getAnnualFinancingRate() {
            return annualFinancingRate;
        }

        public void setAnnualFinancingRate(BigDecimal annualFinancingRate) {
            this.annualFinancingRate = annualFinancingRate;
        }

        public int getDayCountBasis() {
            return dayCountBasis;
        }

        public void setDayCountBasis(int dayCountBasis) {
            this.dayCountBasis = dayCountBasis;
        }

        public String getSource() {
            return source;
        }

        public void setSource(String source) {
            this.source = source;
        }

        public LocalDate getEffectiveDate() {
            return effectiveDate;
        }

        public void setEffectiveDate(LocalDate effectiveDate) {
            this.effectiveDate = effectiveDate;
        }
    }
}
