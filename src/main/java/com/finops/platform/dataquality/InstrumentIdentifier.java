package com.finops.platform.dataquality;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "instrument_identifiers")
public class InstrumentIdentifier {

    @Id
    @Column(name = "mapping_id", nullable = false, updatable = false, length = 64)
    private String mappingId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Column(name = "id_type", nullable = false, updatable = false, length = 32)
    private String idType;

    @Column(name = "id_value", nullable = false, updatable = false, length = 64)
    private String idValue;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected InstrumentIdentifier() {
    }

    public InstrumentIdentifier(
            String mappingId,
            String instrumentId,
            String idType,
            String idValue,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            BitemporalTimestamp timestamp) {
        this.mappingId = mappingId;
        this.instrumentId = instrumentId;
        this.idType = idType;
        this.idValue = idValue;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.timestamp = timestamp;
    }

    public String getMappingId() {
        return mappingId;
    }

    public String getInstrumentId() {
        return instrumentId;
    }

    public String getIdType() {
        return idType;
    }

    public String getIdValue() {
        return idValue;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public void closeEffectiveTo(LocalDate effectiveTo) {
        this.effectiveTo = effectiveTo;
    }
}
