package com.finops.platform.ledger;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "fx_rates")
public class FxRate {

    @Id
    @Column(name = "rate_id", nullable = false, updatable = false, length = 64)
    private String rateId;

    @Column(name = "base_currency", nullable = false, updatable = false, length = 3)
    private String baseCurrency;

    @Column(name = "quote_currency", nullable = false, updatable = false, length = 3)
    private String quoteCurrency;

    @Column(name = "rate", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal rate;

    @Column(name = "effective_date", nullable = false, updatable = false)
    private LocalDate effectiveDate;

    @Column(name = "source", nullable = false, updatable = false, length = 64)
    private String source;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected FxRate() {
    }

    public FxRate(
            String rateId,
            String baseCurrency,
            String quoteCurrency,
            BigDecimal rate,
            LocalDate effectiveDate,
            String source,
            BitemporalTimestamp timestamp) {
        this.rateId = rateId;
        this.baseCurrency = baseCurrency;
        this.quoteCurrency = quoteCurrency;
        this.rate = rate;
        this.effectiveDate = effectiveDate;
        this.source = source;
        this.timestamp = timestamp;
    }

    public String getRateId() {
        return rateId;
    }

    public String getBaseCurrency() {
        return baseCurrency;
    }

    public String getQuoteCurrency() {
        return quoteCurrency;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    public String getSource() {
        return source;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
