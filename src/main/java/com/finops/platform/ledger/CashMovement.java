package com.finops.platform.ledger;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "cash_movements")
public class CashMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "movement_seq", nullable = false, updatable = false)
    private Long movementSeq;

    @Column(name = "movement_id", nullable = false, updatable = false, unique = true, length = 64)
    private String movementId;

    @Column(name = "trade_id", nullable = false, updatable = false, length = 64)
    private String tradeId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "amount", nullable = false, precision = 24, scale = 4, updatable = false)
    private BigDecimal amount;

    @Column(name = "value_date", nullable = false, updatable = false)
    private LocalDate valueDate;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected CashMovement() {
    }

    public CashMovement(
            String movementId,
            String tradeId,
            String accountId,
            String currency,
            BigDecimal amount,
            LocalDate valueDate,
            BitemporalTimestamp timestamp) {
        this.movementId = movementId;
        this.tradeId = tradeId;
        this.accountId = accountId;
        this.currency = currency;
        this.amount = amount;
        this.valueDate = valueDate;
        this.timestamp = timestamp;
    }

    public Long getMovementSeq() {
        return movementSeq;
    }

    public String getMovementId() {
        return movementId;
    }

    public String getTradeId() {
        return tradeId;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getValueDate() {
        return valueDate;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
