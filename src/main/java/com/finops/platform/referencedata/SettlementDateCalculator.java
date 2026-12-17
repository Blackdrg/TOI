package com.finops.platform.referencedata;

import com.finops.platform.common.DecimalRules;
import com.finops.platform.common.MissingDataException;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

/**
 * Computes trade and settlement dates using configured market time zones, holiday calendars, and settlement cycles.
 */
@Service
public class SettlementDateCalculator {

    private final ReferenceConfigProperties config;

    public SettlementDateCalculator(ReferenceConfigProperties config) {
        this.config = config;
    }

    public LocalDate tradeDateFor(Instant executionTime, String settlementCycleId) {
        DecimalRules.requirePresent(executionTime, "executionTime");
        var cycle = config.requireSettlementCycle(settlementCycleId);
        var calendar = config.requireCalendar(cycle.effectiveTradingCalendarId());
        return executionTime.atZone(calendar.zoneId()).toLocalDate();
    }

    public boolean isTradingDay(LocalDate date, String settlementCycleId) {
        DecimalRules.requirePresent(date, "date");
        var cycle = config.requireSettlementCycle(settlementCycleId);
        var calendar = config.requireCalendar(cycle.effectiveTradingCalendarId());
        if (!calendar.isYearVerified(date.getYear())) {
            throw new MissingDataException("Trading calendar " + cycle.effectiveTradingCalendarId()
                    + " has unpublished holidays for year " + date.getYear());
        }
        return calendar.isBusinessDay(date);
    }

    public LocalDate calculateSettlementDate(LocalDate tradeDate, String settlementCycleId) {
        DecimalRules.requirePresent(tradeDate, "tradeDate");
        var cycle = config.requireSettlementCycle(settlementCycleId);
        String settlementCalId = cycle.effectiveSettlementCalendarId();
        var calendar = config.requireCalendar(settlementCalId);
        if (!calendar.isYearVerified(tradeDate.getYear())) {
            throw new MissingDataException("Holiday calendar " + settlementCalId
                    + " has unpublished holidays for year " + tradeDate.getYear()
                    + "; settlement calculation refused");
        }

        LocalDate current = tradeDate;
        int remaining = cycle.daysFor(tradeDate);
        while (remaining > 0) {
            current = current.plusDays(1);
            if (!calendar.isYearVerified(current.getYear())) {
                throw new MissingDataException("Holiday calendar " + settlementCalId
                        + " has unpublished holidays for year " + current.getYear()
                        + "; settlement calculation refused");
            }
            if (calendar.isBusinessDay(current)) {
                remaining--;
            }
        }
        return current;
    }
}
