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
@Table(name = "dividend_entitlements")
public class DividendEntitlement {

    @Id
    @Column(name = "entitlement_id", nullable = false, updatable = false, length = 64)
    private String entitlementId;

    @Column(name = "action_id", nullable = false, updatable = false, length = 64)
    private String actionId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Column(name = "ex_date", nullable = false, updatable = false)
    private LocalDate exDate;

    @Column(name = "position_qty", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal positionQty;

    @Column(name = "cash_amount", nullable = false, precision = 24, scale = 4, updatable = false)
    private BigDecimal cashAmount;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected DividendEntitlement() {
    }

    public DividendEntitlement(
            String entitlementId,
            String actionId,
            String accountId,
            String instrumentId,
            LocalDate exDate,
            BigDecimal positionQty,
            BigDecimal cashAmount,
            String currency,
            BitemporalTimestamp timestamp) {
        this.entitlementId = entitlementId;
        this.actionId = actionId;
        this.accountId = accountId;
        this.instrumentId = instrumentId;
        this.exDate = exDate;
        this.positionQty = positionQty;
        this.cashAmount = cashAmount;
        this.currency = currency;
        this.timestamp = timestamp;
    }

    public String getEntitlementId() {
        return entitlementId;
    }

    public BigDecimal getCashAmount() {
        return cashAmount;
    }

    public BigDecimal getPositionQty() {
        return positionQty;
    }
}
