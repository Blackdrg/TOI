package com.finops.platform.referencedata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finops.platform.common.MissingDataException;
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

    @Test
    void appliesOfficial2027HolidaysForUsUkAndEuEquities() {
        // NYSE 2027: MLK Day 2027-01-18 (Mon) -> 2027-01-15 (Fri) T+1 settles 2027-01-19 (Tue)
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 1, 15), "US_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 1, 19));
        // NYSE 2027: Juneteenth Observed 2027-06-18 (Fri) -> 2027-06-17 (Thu) T+1 settles 2027-06-21 (Mon)
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 6, 17), "US_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 6, 21));
        // LSE 2027: Good Friday 2027-03-26 & Easter Monday 2027-03-29 -> 2027-03-25 (Thu) T+2 settles 2027-03-31 (Wed)
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 3, 25), "UK_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 3, 31));
        // Euronext 2027: Good Friday 2027-03-26 & Easter Monday 2027-03-29 -> 2027-03-25 (Thu) T+2 settles 2027-03-31 (Wed)
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 3, 25), "EU_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 3, 31));
    }

    @Test
    void separatesUsTradingFromSettlementForColumbusDayAndVeteransDay() {
        // US Columbus Day 2027-10-11: NYSE trading is OPEN, Fedwire/DTCC settlement is CLOSED -> T+1 settles 2027-10-12
        LocalDate columbusDay = LocalDate.of(2027, 10, 11);
        assertThat(calculator.isTradingDay(columbusDay, "US_CASH_EQUITY")).isTrue();
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 10, 8), "US_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 10, 12));

        // US Veterans Day 2027-11-11: NYSE trading is OPEN, Fedwire/DTCC settlement is CLOSED -> T+1 from Nov 10 settles Nov 12
        LocalDate veteransDay = LocalDate.of(2027, 11, 11);
        assertThat(calculator.isTradingDay(veteransDay, "US_CASH_EQUITY")).isTrue();
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 11, 10), "US_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 11, 12));
    }

    @Test
    void verifies2027SettlementDatesForUsUkAndEuAroundGoodFridayJuneteenthAndChristmas() {
        // US (T+1): 25 Mar -> 29 Mar, 17 Jun -> 21 Jun, 23 Dec -> 27 Dec
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 3, 25), "US_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 3, 29));
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 6, 17), "US_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 6, 21));
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 12, 23), "US_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 12, 27));

        // UK: 25 Mar -> 31 Mar (T+2 pre-Oct 11), 17 Jun -> 21 Jun (T+2), 23 Dec -> 24 Dec (T+1 post-Oct 11)
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 3, 25), "UK_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 6, 17), "UK_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 6, 21));
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 12, 23), "UK_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 12, 24));

        // EU: 25 Mar -> 31 Mar (T+2 pre-Oct 11), 17 Jun -> 21 Jun (T+2), 23 Dec -> 24 Dec (T+1 post-Oct 11)
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 3, 25), "EU_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 6, 17), "EU_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 6, 21));
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 12, 23), "EU_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 12, 24));
    }

    @Test
    void transitionsUkAndEuFromT2ToT1On20271011() {
        // Pre-transition: 2027-10-08 (Fri) -> T+2 -> 2027-10-12 (Tue)
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 10, 8), "UK_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 10, 12));
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 10, 8), "EU_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 10, 12));

        // On/after 2027-10-11 (Mon): T+1 -> 2027-10-12 (Tue)
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 10, 11), "UK_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 10, 12));
        assertThat(calculator.calculateSettlementDate(LocalDate.of(2027, 10, 11), "EU_CASH_EQUITY"))
                .isEqualTo(LocalDate.of(2027, 10, 12));
    }

    @Test
    void refusesSettlementCalculationWhen2027ExchangeHolidaysAreUnpublished() {
        // NSE India 2027 holiday circular is unpublished -> must refuse 2027 settlement
        assertThatThrownBy(() -> calculator.calculateSettlementDate(LocalDate.of(2027, 1, 25), "IN_CASH_EQUITY"))
                .isInstanceOf(MissingDataException.class)
                .hasMessageContaining("unpublished holidays for year 2027");

        // Cross-year trade on 2026-12-31 settling in Jan 2027 -> must also refuse
        assertThatThrownBy(() -> calculator.calculateSettlementDate(LocalDate.of(2026, 12, 31), "IN_CASH_EQUITY"))
                .isInstanceOf(MissingDataException.class)
                .hasMessageContaining("unpublished holidays for year 2027");
    }
}
