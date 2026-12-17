package com.finops.platform.reconciliation;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.ledger.Side;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "external_confirmations")
public class ExternalConfirmation {

    @Id
    @Column(name = "confirmation_id", nullable = false, updatable = false, length = 64)
    private String confirmationId;

    @Column(name = "external_ref", nullable = false, updatable = false, length = 64)
    private String externalRef;

    @Column(name = "source_system", nullable = false, updatable = false, length = 64)
    private String sourceSystem;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId = "TENANT-1";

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

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "trade_date", nullable = false, updatable = false)
    private LocalDate tradeDate;

    @Column(name = "settlement_date", nullable = false, updatable = false)
    private LocalDate settlementDate;

    @Column(name = "settlement_instruction", nullable = false, updatable = false, length = 128)
    private String settlementInstruction;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 16)
    private MatchStatus matchStatus;

    @Column(name = "matched_trade_id", length = 64)
    private String matchedTradeId;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected ExternalConfirmation() {
    }

    public ExternalConfirmation(
            String confirmationId,
            String externalRef,
            String sourceSystem,
            String accountId,
            String instrumentId,
            String counterpartyId,
            Side side,
            BigDecimal quantity,
            BigDecimal price,
            String currency,
            LocalDate tradeDate,
            LocalDate settlementDate,
            String settlementInstruction,
            BitemporalTimestamp timestamp) {
        this.confirmationId = confirmationId;
        this.externalRef = externalRef;
        this.sourceSystem = sourceSystem;
        this.accountId = accountId;
        this.instrumentId = instrumentId;
        this.counterpartyId = counterpartyId;
        this.side = side;
        this.quantity = quantity;
        this.price = price;
        this.currency = currency;
        this.tradeDate = tradeDate;
        this.settlementDate = settlementDate;
        this.settlementInstruction = settlementInstruction;
        this.matchStatus = MatchStatus.UNMATCHED;
        this.timestamp = timestamp;
    }

    public String getConfirmationId() {
        return confirmationId;
    }

    public String getExternalRef() {
        return externalRef;
    }

    public String getSourceSystem() {
        return sourceSystem;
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

    public String getCurrency() {
        return currency;
    }

    public LocalDate getTradeDate() {
        return tradeDate;
    }

    public LocalDate getSettlementDate() {
        return settlementDate;
    }

    public String getSettlementInstruction() {
        return settlementInstruction;
    }

    public MatchStatus getMatchStatus() {
        return matchStatus;
    }

    public String getMatchedTradeId() {
        return matchedTradeId;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public void markMatched(String tradeId) {
        this.matchStatus = MatchStatus.MATCHED;
        this.matchedTradeId = tradeId;
    }

    public void markException() {
        this.matchStatus = MatchStatus.EXCEPTION;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }
}
