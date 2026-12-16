package com.finops.platform.connectors;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    @Column(name = "event_id", nullable = false, updatable = false, length = 64)
    private String eventId;

    @Column(name = "topic", nullable = false, updatable = false, length = 128)
    private String topic;

    @Column(name = "partition_key", nullable = false, updatable = false, length = 128)
    private String partitionKey;

    @Column(name = "payload", nullable = false, updatable = false, length = 4000)
    private String payload;

    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "last_error", length = 512)
    private String lastError;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OutboxEvent() {
    }

    public OutboxEvent(String eventId, String topic, String partitionKey, String payload, Instant now) {
        this.eventId = eventId;
        this.topic = topic;
        this.partitionKey = partitionKey;
        this.payload = payload;
        this.status = "PENDING";
        this.retryCount = 0;
        this.nextAttemptAt = now;
        this.createdAt = now;
    }

    public String getEventId() {
        return eventId;
    }

    public String getTopic() {
        return topic;
    }

    public String getPartitionKey() {
        return partitionKey;
    }

    public String getPayload() {
        return payload;
    }

    public String getStatus() {
        return status;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public String getLastError() {
        return lastError;
    }

    public void markPublished() {
        this.status = "PUBLISHED";
        this.lastError = null;
    }

    public void recordFailure(String error, int maxRetries, Instant nextAttempt) {
        this.retryCount++;
        this.lastError = error != null && error.length() > 512 ? error.substring(0, 512) : error;
        this.nextAttemptAt = nextAttempt;
        if (this.retryCount >= maxRetries) {
            this.status = "DEAD_LETTER";
        }
    }
}
