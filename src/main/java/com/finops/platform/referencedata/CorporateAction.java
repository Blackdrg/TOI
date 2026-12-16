package com.finops.platform.referencedata;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "corporate_actions")
public class CorporateAction {

    @Id
    @Column(name = "action_id", nullable = false, updatable = false, length = 64)
    private String actionId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Column(name = "action_type", nullable = false, updatable = false, length = 32)
    private String actionType;

    @Column(name = "ex_date", nullable = false, updatable = false)
    private LocalDate exDate;

    @Column(name = "factor", precision = 24, scale = 8, updatable = false)
    private BigDecimal factor;

    @Column(name = "cash_amount", precision = 24, scale = 8, updatable = false)
    private BigDecimal cashAmount;

    @Column(name = "currency", length = 3, updatable = false)
    private String currency;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected CorporateAction() {
    }

    public CorporateAction(
            String actionId,
            String instrumentId,
            String actionType,
            LocalDate exDate,
            BigDecimal factor,
            BigDecimal cashAmount,
            String currency,
            BitemporalTimestamp timestamp) {
        this.actionId = actionId;
        this.instrumentId = instrumentId;
        this.actionType = actionType;
        this.exDate = exDate;
        this.factor = factor;
        this.cashAmount = cashAmount;
        this.currency = currency;
        this.timestamp = timestamp;
    }

    public String getActionId() {
        return actionId;
    }

    public String getInstrumentId() {
        return instrumentId;
    }

    public String getActionType() {
        return actionType;
    }

    public LocalDate getExDate() {
        return exDate;
    }

    public BigDecimal getFactor() {
        return factor;
    }

    public BigDecimal getCashAmount() {
        return cashAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
