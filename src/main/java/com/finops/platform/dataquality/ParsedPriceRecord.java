package com.finops.platform.dataquality;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Canonical intermediate record produced by format-specific parsers.
 * Fields may be null if missing in the raw input (never silently filled).
 */
public record ParsedPriceRecord(
        String rawIdentifier,
        String idType,
        BigDecimal price,
        String currency,
        Instant eventTime,
        int lineNumber) {
}
