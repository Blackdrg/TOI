package com.finops.platform.dataquality;

import com.finops.platform.common.DecimalRules;
import com.finops.platform.referencedata.CorporateAction;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Applies splits, dividends, and mergers to unadjusted prices while keeping unadjusted history intact.
 */
@Component
public class CorporateActionAdjuster {

    public BigDecimal adjustPrice(BigDecimal unadjustedPrice, LocalDate priceDate, List<CorporateAction> actions) {
        DecimalRules.requirePresent(unadjustedPrice, "unadjustedPrice");
        DecimalRules.requirePresent(priceDate, "priceDate");

        BigDecimal adjusted = unadjustedPrice;
        if (actions == null || actions.isEmpty()) {
            return DecimalRules.scalePrice(adjusted, "adjustedPrice");
        }

        // Apply actions whose exDate is strictly after the historical price date
        for (CorporateAction action : actions) {
            if (!action.getExDate().isAfter(priceDate)) {
                continue;
            }
            switch (action.getActionType().toUpperCase()) {
                case "SPLIT", "MERGER" -> {
                    if (action.getFactor() != null && action.getFactor().compareTo(BigDecimal.ZERO) > 0) {
                        adjusted = adjusted.divide(action.getFactor(), DecimalRules.CALC_CONTEXT);
                    }
                }
                case "DIVIDEND" -> {
                    if (action.getCashAmount() != null) {
                        adjusted = adjusted.subtract(action.getCashAmount(), DecimalRules.CALC_CONTEXT);
                    }
                }
                default -> {
                    // SYMBOL_CHANGE or informational actions do not alter price
                }
            }
        }
        return DecimalRules.scalePrice(adjusted, "adjustedPrice");
    }
}
