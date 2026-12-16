package com.finops.platform.referencedata;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "counterparties")
public class Counterparty {

    @Id
    @Column(name = "counterparty_id", nullable = false, updatable = false, length = 64)
    private String counterpartyId;

    @Column(name = "name", nullable = false, updatable = false, length = 128)
    private String name;

    @Column(name = "lei", updatable = false, length = 20)
    private String lei;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected Counterparty() {
    }

    public Counterparty(String counterpartyId, String name, String lei, BitemporalTimestamp timestamp) {
        this.counterpartyId = counterpartyId;
        this.name = name;
        this.lei = lei;
        this.timestamp = timestamp;
    }

    public String getCounterpartyId() {
        return counterpartyId;
    }

    public String getName() {
        return name;
    }

    public String getLei() {
        return lei;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
