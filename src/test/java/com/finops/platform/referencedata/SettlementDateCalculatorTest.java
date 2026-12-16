package com.finops.platform.referencedata;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class SettlementDateCalculatorTest {

    @Autowired
    private SettlementDateCalculator calculator;

    @Test
    void skipsWeekendsAndConfiguredHolidaysForUsCashEquity() {
        // 2026-12-24 (Thu) -> 2026-12-25 is Christmas holiday, 26/27 weekend -> T+1 is 2026-12-28 (Mon)
        LocalDate settlement = calculator.calculateSettlementDate(LocalDate.of(2026, 12, 24), "US_CASH_EQUITY");
        assertThat(settlement).isEqualTo(LocalDate.of(2026, 12, 28));
    }

    @Test
    void resolvesTradeDateInMarketTimeZone() {
        // 2026-07-02T02:00:00Z is 2026-07-01T22:00 in America/New_York
        LocalDate tradeDate = calculator.tradeDateFor(Instant.parse("2026-07-02T02:00:00Z"), "US_CASH_EQUITY");
        assertThat(tradeDate).isEqualTo(LocalDate.of(2026, 7, 1));
    }
}
