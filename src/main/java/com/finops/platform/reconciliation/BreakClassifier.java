package com.finops.platform.reconciliation;

import com.finops.platform.ledger.Trade;
import org.springframework.stereotype.Component;

@Component
public class BreakClassifier {

    public BreakType classify(Trade internalTrade, ExternalConfirmation external, boolean hasCorporateActionOnDate) {
        if (internalTrade == null) {
            return BreakType.MISSING_BOOKING;
        }
        if (hasCorporateActionOnDate && internalTrade.getQuantity().compareTo(external.getQuantity()) != 0) {
            return BreakType.CORPORATE_ACTION;
        }
        if (internalTrade.getQuantity().compareTo(external.getQuantity()) != 0) {
            return BreakType.QUANTITY;
        }
        if (internalTrade.getPrice().compareTo(external.getPrice()) != 0) {
            return BreakType.PRICE;
        }
        if (!internalTrade.getSettlementDate().equals(external.getSettlementDate())) {
            return BreakType.TIMING;
        }
        if (external.getSettlementInstruction() == null || external.getSettlementInstruction().isBlank()) {
            return BreakType.SETTLEMENT_INSTRUCTION;
        }
        return BreakType.SETTLEMENT_INSTRUCTION;
    }
}
