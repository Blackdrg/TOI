package com.finops.platform.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.junit.jupiter.api.Test;

class DecimalRulesTest {

    @Test
    void computesNotionalWithHalfEvenRounding() {
        BigDecimal notional = DecimalRules.computeNotional(
                new BigDecimal("100.00000000"),
                new BigDecimal("12.345"),
                2,
                RoundingMode.HALF_EVEN);
        assertThat(notional).isEqualByComparingTo("1234.50");

        BigDecimal halfEvenTie = DecimalRules.computeNotional(
                new BigDecimal("1"),
                new BigDecimal("2.505"),
                2,
                RoundingMode.HALF_EVEN);
        assertThat(halfEvenTie).isEqualByComparingTo("2.50");
    }

    @Test
    void failsFastOnMissingDataInsteadOfSilentlyFilling() {
        assertThatThrownBy(() -> DecimalRules.requirePresent(null, "price"))
                .isInstanceOf(MissingDataException.class)
                .hasMessageContaining("price");
    }
}
