package com.finops.platform.referencedata;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "instruments")
public class Instrument {

    @Id
    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Column(name = "symbol", nullable = false, updatable = false, length = 32)
    private String symbol;

    @Column(name = "isin", updatable = false, length = 12)
    private String isin;

    @Column(name = "asset_class", nullable = false, updatable = false, length = 32)
    private String assetClass;

    @Column(name = "currency", nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(name = "settlement_cycle_id", nullable = false, updatable = false, length = 64)
    private String settlementCycleId;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected Instrument() {
    }

    public Instrument(
            String instrumentId,
            String symbol,
            String isin,
            String assetClass,
            String currency,
            String settlementCycleId,
            BitemporalTimestamp timestamp) {
        this.instrumentId = instrumentId;
        this.symbol = symbol;
        this.isin = isin;
        this.assetClass = assetClass;
        this.currency = currency;
        this.settlementCycleId = settlementCycleId;
        this.timestamp = timestamp;
    }

    public String getInstrumentId() {
        return instrumentId;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getIsin() {
        return isin;
    }

    public String getAssetClass() {
        return assetClass;
    }

    public String getCurrency() {
        return currency;
    }

    public String getSettlementCycleId() {
        return settlementCycleId;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
