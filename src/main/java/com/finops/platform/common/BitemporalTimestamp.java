package com.finops.platform.common;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/**
 * Bitemporal timestamp pair required on all append-only records so any past report can be reproduced.
 */
@Embeddable
public class BitemporalTimestamp {

    @Column(name = "event_time", nullable = false, updatable = false)
    private Instant eventTime;

    @Column(name = "recorded_time", nullable = false, updatable = false)
    private Instant recordedTime;

    protected BitemporalTimestamp() {
    }

    public BitemporalTimestamp(Instant eventTime, Instant recordedTime) {
        this.eventTime = DecimalRules.requirePresent(eventTime, "eventTime");
        this.recordedTime = DecimalRules.requirePresent(recordedTime, "recordedTime");
    }

    public Instant getEventTime() {
        return eventTime;
    }

    public Instant getRecordedTime() {
        return recordedTime;
    }
}
