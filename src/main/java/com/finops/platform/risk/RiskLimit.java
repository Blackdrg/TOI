package com.finops.platform.risk;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "risk_limits")
public class RiskLimit {

    @Id
    @Column(name = "limit_id", nullable = false, updatable = false, length = 64)
    private String limitId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "max_gross_exposure", nullable = false, precision = 24, scale = 4, updatable = false)
    private BigDecimal maxGrossExposure;

    @Column(name = "max_single_name_pct", nullable = false, updatable = false)
    private double maxSingleNamePct;

    @Column(name = "max_var_99", nullable = false, precision = 24, scale = 4, updatable = false)
    private BigDecimal maxVar99;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected RiskLimit() {
    }

    public RiskLimit(
            String limitId,
            String accountId,
            BigDecimal maxGrossExposure,
            double maxSingleNamePct,
            BigDecimal maxVar99,
            String currency,
            BitemporalTimestamp timestamp) {
        this.limitId = limitId;
        this.accountId = accountId;
        this.maxGrossExposure = maxGrossExposure;
        this.maxSingleNamePct = maxSingleNamePct;
        this.maxVar99 = maxVar99;
        this.currency = currency;
        this.timestamp = timestamp;
    }

    public String getLimitId() {
        return limitId;
    }

    public String getAccountId() {
        return accountId;
    }

    public BigDecimal getMaxGrossExposure() {
        return maxGrossExposure;
    }

    public double getMaxSingleNamePct() {
        return maxSingleNamePct;
    }

    public BigDecimal getMaxVar99() {
        return maxVar99;
    }

    public String getCurrency() {
        return currency;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
