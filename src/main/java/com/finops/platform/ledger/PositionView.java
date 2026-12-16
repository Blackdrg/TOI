package com.finops.platform.ledger;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Deterministic position state derived from replaying append-only trade ledger entries.
 */
public record PositionView(
        String accountId,
        String instrumentId,
        String currency,
        BigDecimal netQuantity,
        BigDecimal grossBuyQuantity,
        BigDecimal grossSellQuantity,
        BigDecimal netCashImpact,
        int tradeCount,
        Instant asOfEventTime,
        Instant asOfRecordedTime) {
}
