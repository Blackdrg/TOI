package com.finops.platform.audit;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_events")
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "seq_no", nullable = false, updatable = false)
    private Long seqNo;

    @Column(name = "event_id", nullable = false, updatable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "actor", nullable = false, updatable = false, length = 128)
    private String actor;

    @Column(name = "action", nullable = false, updatable = false, length = 64)
    private String action;

    @Column(name = "entity_type", nullable = false, updatable = false, length = 64)
    private String entityType;

    @Column(name = "entity_id", nullable = false, updatable = false, length = 128)
    private String entityId;

    @Column(name = "payload_hash", nullable = false, updatable = false, length = 64)
    private String payloadHash;

    @Column(name = "previous_hash", nullable = false, updatable = false, length = 64)
    private String previousHash;

    @Column(name = "entry_hash", nullable = false, updatable = false, length = 64)
    private String entryHash;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected AuditEvent() {
    }

    public AuditEvent(
            String eventId,
            String actor,
            String action,
            String entityType,
            String entityId,
            String payloadHash,
            String previousHash,
            String entryHash,
            BitemporalTimestamp timestamp) {
        this.eventId = eventId;
        this.actor = actor;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.payloadHash = payloadHash;
        this.previousHash = previousHash;
        this.entryHash = entryHash;
        this.timestamp = timestamp;
    }

    public Long getSeqNo() {
        return seqNo;
    }

    public String getEventId() {
        return eventId;
    }

    public String getActor() {
        return actor;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public String getPreviousHash() {
        return previousHash;
    }

    public String getEntryHash() {
        return entryHash;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
