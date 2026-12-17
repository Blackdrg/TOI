package com.finops.platform.referencedata;

import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalized configuration for currencies, holiday calendars, time zones, and settlement cycles.
 */
@ConfigurationProperties(prefix = "finops.reference")
public class ReferenceConfigProperties {

    private Map<String, CurrencySpec> currencies = new HashMap<>();
    private Map<String, CalendarSpec> calendars = new HashMap<>();
    private Map<String, SettlementCycleSpec> settlementCycles = new HashMap<>();

    public Map<String, CurrencySpec> getCurrencies() {
        return currencies;
    }

    public void setCurrencies(Map<String, CurrencySpec> currencies) {
        this.currencies = currencies;
    }

    public Map<String, CalendarSpec> getCalendars() {
        return calendars;
    }

    public void setCalendars(Map<String, CalendarSpec> calendars) {
        this.calendars = calendars;
    }

    public Map<String, SettlementCycleSpec> getSettlementCycles() {
        return settlementCycles;
    }

    public void setSettlementCycles(Map<String, SettlementCycleSpec> settlementCycles) {
        this.settlementCycles = settlementCycles;
    }

    public CurrencySpec requireCurrency(String code) {
        CurrencySpec spec = currencies.get(code);
        if (spec == null) {
            throw new IllegalArgumentException("Unconfigured currency: " + code);
        }
        return spec;
    }

    public CalendarSpec requireCalendar(String calendarId) {
        CalendarSpec spec = calendars.get(calendarId);
        if (spec == null) {
            throw new IllegalArgumentException("Unconfigured holiday calendar: " + calendarId);
        }
        return spec;
    }

    public SettlementCycleSpec requireSettlementCycle(String cycleId) {
        SettlementCycleSpec spec = settlementCycles.get(cycleId);
        if (spec == null) {
            throw new IllegalArgumentException("Unconfigured settlement cycle: " + cycleId);
        }
        return spec;
    }

    public static class CurrencySpec {
        private String code;
        private int decimalPlaces = 2;
        private RoundingMode roundingMode = RoundingMode.HALF_EVEN;

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }

        public int getDecimalPlaces() {
            return decimalPlaces;
        }

        public void setDecimalPlaces(int decimalPlaces) {
            this.decimalPlaces = decimalPlaces;
        }

        public RoundingMode getRoundingMode() {
            return roundingMode;
        }

        public void setRoundingMode(RoundingMode roundingMode) {
            this.roundingMode = roundingMode;
        }
    }

    public static class CalendarSpec {
        private String timeZone = "UTC";
        private Set<DayOfWeek> weekendDays = new HashSet<>(Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
        private Set<LocalDate> holidays = new HashSet<>();
        private Set<Integer> verifiedYears = new HashSet<>();

        public String getTimeZone() {
            return timeZone;
        }

        public void setTimeZone(String timeZone) {
            this.timeZone = timeZone;
        }

        public ZoneId zoneId() {
            return ZoneId.of(timeZone);
        }

        public Set<DayOfWeek> getWeekendDays() {
            return weekendDays;
        }

        public void setWeekendDays(Set<DayOfWeek> weekendDays) {
            this.weekendDays = weekendDays;
        }

        public Set<LocalDate> getHolidays() {
            return holidays;
        }

        public void setHolidays(Set<LocalDate> holidays) {
            this.holidays = holidays;
        }

        public Set<Integer> getVerifiedYears() {
            return verifiedYears;
        }

        public void setVerifiedYears(Set<Integer> verifiedYears) {
            this.verifiedYears = verifiedYears;
        }

        public boolean isYearVerified(int year) {
            return verifiedYears.contains(year);
        }

        public boolean isBusinessDay(LocalDate date) {
            return !weekendDays.contains(date.getDayOfWeek()) && !holidays.contains(date);
        }
    }

    public static class SettlementCycleSpec {
        private String calendarId;
        private String tradingCalendarId;
        private String settlementCalendarId;
        private int days;
        private List<EffectiveDaysRule> transitions = new ArrayList<>();

        public String getCalendarId() {
            return calendarId;
        }

        public void setCalendarId(String calendarId) {
            this.calendarId = calendarId;
        }

        public String getTradingCalendarId() {
            return tradingCalendarId;
        }

        public void setTradingCalendarId(String tradingCalendarId) {
            this.tradingCalendarId = tradingCalendarId;
        }

        public String getSettlementCalendarId() {
            return settlementCalendarId;
        }

        public void setSettlementCalendarId(String settlementCalendarId) {
            this.settlementCalendarId = settlementCalendarId;
        }

        public String effectiveTradingCalendarId() {
            return tradingCalendarId != null && !tradingCalendarId.isBlank() ? tradingCalendarId : calendarId;
        }

        public String effectiveSettlementCalendarId() {
            return settlementCalendarId != null && !settlementCalendarId.isBlank() ? settlementCalendarId : calendarId;
        }

        public int getDays() {
            return days;
        }

        public void setDays(int days) {
            this.days = days;
        }

        public List<EffectiveDaysRule> getTransitions() {
            return transitions;
        }

        public void setTransitions(List<EffectiveDaysRule> transitions) {
            this.transitions = transitions;
        }

        public int daysFor(LocalDate tradeDate) {
            int effective = days;
            LocalDate bestDate = null;
            for (EffectiveDaysRule rule : transitions) {
                if (rule.getEffectiveFrom() != null && !tradeDate.isBefore(rule.getEffectiveFrom())) {
                    if (bestDate == null || rule.getEffectiveFrom().isAfter(bestDate)) {
                        bestDate = rule.getEffectiveFrom();
                        effective = rule.getDays();
                    }
                }
            }
            return effective;
        }
    }

    public static class EffectiveDaysRule {
        private LocalDate effectiveFrom;
        private int days;

        public LocalDate getEffectiveFrom() {
            return effectiveFrom;
        }

        public void setEffectiveFrom(LocalDate effectiveFrom) {
            this.effectiveFrom = effectiveFrom;
        }

        public int getDays() {
            return days;
        }

        public void setDays(int days) {
            this.days = days;
        }
    }
}
