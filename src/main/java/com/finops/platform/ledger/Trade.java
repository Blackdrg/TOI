package com.finops.platform.ledger;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Append-only trade ledger entry. Corrections are recorded as new reversal/replacement entries, never mutated.
 */
@Entity
@Table(name = "trades")
public class Trade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ledger_seq", nullable = false, updatable = false)
    private Long ledgerSeq;

    @Column(name = "trade_id", nullable = false, updatable = false, length = 64)
    private String tradeId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Column(name = "counterparty_id", nullable = false, updatable = false, length = 64)
    private String counterpartyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", nullable = false, updatable = false, length = 8)
    private Side side;

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal quantity;

    @Column(name = "price", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal price;

    @Column(name = "notional", nullable = false, precision = 24, scale = 4, updatable = false)
    private BigDecimal notional;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "trade_date", nullable = false, updatable = false)
    private LocalDate tradeDate;

    @Column(name = "settlement_date", nullable = false, updatable = false)
    private LocalDate settlementDate;

    @Column(name = "source_system", nullable = false, updatable = false, length = 64)
    private String sourceSystem;

    @Column(name = "formula_version", nullable = false, updatable = false, length = 32)
    private String formulaVersion;

    @Column(name = "reversal_of_trade_id", updatable = false, length = 64)
    private String reversalOfTradeId;

    @Column(name = "idempotency_key", updatable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "amended_from_trade_id", updatable = false, length = 64)
    private String amendedFromTradeId;

    @Column(name = "status", nullable = false, length = 16)
    private String status = "ACTIVE";

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected Trade() {
    }

    public Trade(
            String tradeId,
            String accountId,
            String instrumentId,
            String counterpartyId,
            Side side,
            BigDecimal quantity,
            BigDecimal price,
            BigDecimal notional,
            String currency,
            LocalDate tradeDate,
            LocalDate settlementDate,
            String sourceSystem,
            String formulaVersion,
            String reversalOfTradeId,
            BitemporalTimestamp timestamp) {
        this.tradeId = tradeId;
        this.accountId = accountId;
        this.instrumentId = instrumentId;
        this.counterpartyId = counterpartyId;
        this.side = side;
        this.quantity = quantity;
        this.price = price;
        this.notional = notional;
        this.currency = currency;
        this.tradeDate = tradeDate;
        this.settlementDate = settlementDate;
        this.sourceSystem = sourceSystem;
        this.formulaVersion = formulaVersion;
        this.reversalOfTradeId = reversalOfTradeId;
        this.timestamp = timestamp;
    }

    public Long getLedgerSeq() {
        return ledgerSeq;
    }

    public String getTradeId() {
        return tradeId;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getInstrumentId() {
        return instrumentId;
    }

    public String getCounterpartyId() {
        return counterpartyId;
    }

    public Side getSide() {
        return side;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getNotional() {
        return notional;
    }

    public String getCurrency() {
        return currency;
    }

    public LocalDate getTradeDate() {
        return tradeDate;
    }

    public LocalDate getSettlementDate() {
        return settlementDate;
    }

    public String getSourceSystem() {
        return sourceSystem;
    }

    public String getFormulaVersion() {
        return formulaVersion;
    }

    public String getReversalOfTradeId() {
        return reversalOfTradeId;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getAmendedFromTradeId() {
        return amendedFromTradeId;
    }

    public void setAmendedFromTradeId(String amendedFromTradeId) {
        this.amendedFromTradeId = amendedFromTradeId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getVersion() {
        return version;
    }
}
