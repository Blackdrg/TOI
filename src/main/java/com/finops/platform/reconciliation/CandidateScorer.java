package com.finops.platform.reconciliation;

import com.finops.platform.ledger.Trade;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;

/**
 * Weighted sum candidate scorer across security, quantity, price, date, and counterparty.
 */
@Component
public class CandidateScorer {

    public static final double DEFAULT_THRESHOLD = 0.85;

    private static final double W_SECURITY = 0.30;
    private static final double W_QUANTITY = 0.25;
    private static final double W_PRICE = 0.20;
    private static final double W_DATE = 0.15;
    private static final double W_COUNTERPARTY = 0.10;

    public double score(Trade trade, ExternalConfirmation conf) {
        double secScore = trade.getInstrumentId().equals(conf.getInstrumentId()) ? 1.0 : 0.0;
        double qtyScore = proximityScore(trade.getQuantity(), conf.getQuantity(), 0.05);
        double pxScore = proximityScore(trade.getPrice(), conf.getPrice(), 0.01);
        long dateDiff = Math.abs(ChronoUnit.DAYS.between(trade.getTradeDate(), conf.getTradeDate()));
        double dateScore = dateDiff == 0 ? 1.0 : (dateDiff <= 2 ? 0.5 : 0.0);
        double cpScore = trade.getCounterpartyId().equals(conf.getCounterpartyId()) ? 1.0 : 0.0;

        return W_SECURITY * secScore
                + W_QUANTITY * qtyScore
                + W_PRICE * pxScore
                + W_DATE * dateScore
                + W_COUNTERPARTY * cpScore;
    }

    private static double proximityScore(BigDecimal a, BigDecimal b, double maxRelDiff) {
        if (a.compareTo(b) == 0) {
            return 1.0;
        }
        double da = a.doubleValue();
        double db = b.doubleValue();
        double denom = Math.max(Math.abs(da), 1e-9);
        double relDiff = Math.abs(da - db) / denom;
        if (relDiff >= maxRelDiff) {
            return 0.0;
        }
        return 1.0 - (relDiff / maxRelDiff);
    }
}
