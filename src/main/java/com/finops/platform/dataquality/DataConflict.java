package com.finops.platform.dataquality;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "data_conflicts")
public class DataConflict {

    @Id
    @Column(name = "conflict_id", nullable = false, updatable = false, length = 64)
    private String conflictId;

    @Column(name = "entity_type", nullable = false, updatable = false, length = 64)
    private String entityType;

    @Column(name = "entity_id", nullable = false, updatable = false, length = 128)
    private String entityId;

    @Column(name = "field_name", nullable = false, updatable = false, length = 64)
    private String fieldName;

    @Column(name = "candidates_json", nullable = false, updatable = false, length = 4000)
    private String candidatesJson;

    @Column(name = "chosen_source", length = 64)
    private String chosenSource;

    @Column(name = "chosen_value", length = 512)
    private String chosenValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ConflictStatus status;

    @Column(name = "reviewer", length = 128)
    private String reviewer;

    @Column(name = "resolution_note", length = 512)
    private String resolutionNote;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected DataConflict() {
    }

    public DataConflict(
            String conflictId,
            String entityType,
            String entityId,
            String fieldName,
            String candidatesJson,
            String chosenSource,
            String chosenValue,
            BitemporalTimestamp timestamp) {
        this.conflictId = conflictId;
        this.entityType = entityType;
        this.entityId = entityId;
        this.fieldName = fieldName;
        this.candidatesJson = candidatesJson;
        this.chosenSource = chosenSource;
        this.chosenValue = chosenValue;
        this.status = ConflictStatus.OPEN;
        this.timestamp = timestamp;
    }

    public String getConflictId() {
        return conflictId;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getFieldName() {
        return fieldName;
    }

    public String getCandidatesJson() {
        return candidatesJson;
    }

    public String getChosenSource() {
        return chosenSource;
    }

    public String getChosenValue() {
        return chosenValue;
    }

    public ConflictStatus getStatus() {
        return status;
    }

    public String getReviewer() {
        return reviewer;
    }

    public String getResolutionNote() {
        return resolutionNote;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public void resolve(String reviewer, String chosenSource, String chosenValue, String note) {
        this.reviewer = reviewer;
        this.chosenSource = chosenSource;
        this.chosenValue = chosenValue;
        this.resolutionNote = note;
        this.status = ConflictStatus.RESOLVED;
    }
}
