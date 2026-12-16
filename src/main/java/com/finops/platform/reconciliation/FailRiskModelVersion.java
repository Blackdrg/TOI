package com.finops.platform.reconciliation;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "fail_risk_model_versions")
public class FailRiskModelVersion {

    @Id
    @Column(name = "model_version_id", nullable = false, updatable = false, length = 64)
    private String modelVersionId;

    @Column(name = "version_number", nullable = false, updatable = false)
    private int versionNumber;

    @Column(name = "intercept", nullable = false, updatable = false)
    private double intercept;

    @Column(name = "weights_json", nullable = false, updatable = false, length = 512)
    private String weightsJson;

    @Column(name = "training_sample_count", nullable = false, updatable = false)
    private int trainingSampleCount;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "trained_by", nullable = false, updatable = false, length = 128)
    private String trainedBy;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected FailRiskModelVersion() {
    }

    public FailRiskModelVersion(
            String modelVersionId,
            int versionNumber,
            double intercept,
            String weightsJson,
            int trainingSampleCount,
            boolean active,
            String trainedBy,
            BitemporalTimestamp timestamp) {
        this.modelVersionId = modelVersionId;
        this.versionNumber = versionNumber;
        this.intercept = intercept;
        this.weightsJson = weightsJson;
        this.trainingSampleCount = trainingSampleCount;
        this.active = active;
        this.trainedBy = trainedBy;
        this.timestamp = timestamp;
    }

    public String getModelVersionId() {
        return modelVersionId;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public double getIntercept() {
        return intercept;
    }

    public String getWeightsJson() {
        return weightsJson;
    }

    public int getTrainingSampleCount() {
        return trainingSampleCount;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        this.active = false;
    }
}
