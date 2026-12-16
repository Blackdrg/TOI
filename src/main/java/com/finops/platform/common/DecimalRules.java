package com.finops.platform.common;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Explicit precision and rounding rules for financial calculations.
 * Money and quantities use BigDecimal; missing values fail fast rather than being silently defaulted.
 */
public final class DecimalRules {

    public static final int QUANTITY_SCALE = 8;
    public static final int PRICE_SCALE = 8;
    public static final int DEFAULT_MONEY_SCALE = 4;
    public static final RoundingMode DEFAULT_ROUNDING = RoundingMode.HALF_EVEN;
    public static final MathContext CALC_CONTEXT = new MathContext(34, DEFAULT_ROUNDING);

    private DecimalRules() {
    }

    public static BigDecimal scaleQuantity(BigDecimal value, String fieldName) {
        BigDecimal nonNull = requirePresent(value, fieldName);
        return nonNull.setScale(QUANTITY_SCALE, DEFAULT_ROUNDING);
    }

    public static BigDecimal scalePrice(BigDecimal value, String fieldName) {
        BigDecimal nonNull = requirePresent(value, fieldName);
        return nonNull.setScale(PRICE_SCALE, DEFAULT_ROUNDING);
    }

    public static BigDecimal scaleMoney(BigDecimal value, int scale, RoundingMode roundingMode, String fieldName) {
        BigDecimal nonNull = requirePresent(value, fieldName);
        RoundingMode mode = Objects.requireNonNullElse(roundingMode, DEFAULT_ROUNDING);
        return nonNull.setScale(scale, mode);
    }

    public static BigDecimal computeNotional(BigDecimal quantity, BigDecimal price, int currencyScale, RoundingMode roundingMode) {
        BigDecimal q = requirePresent(quantity, "quantity");
        BigDecimal p = requirePresent(price, "price");
        BigDecimal raw = q.multiply(p, CALC_CONTEXT);
        return scaleMoney(raw, currencyScale, roundingMode, "notional");
    }

    public static <T> T requirePresent(T value, String fieldName) {
        if (value == null) {
            throw new MissingDataException("Required field '" + fieldName + "' is missing");
        }
        return value;
    }

    public static BigDecimal requirePositive(BigDecimal value, String fieldName) {
        BigDecimal nonNull = requirePresent(value, fieldName);
        if (nonNull.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Field '" + fieldName + "' must be positive, got: " + nonNull);
        }
        return nonNull;
    }
}
