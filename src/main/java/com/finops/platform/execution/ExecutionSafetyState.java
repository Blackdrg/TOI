package com.finops.platform.execution;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "execution_safety_state")
public class ExecutionSafetyState {

    @Id
    @Column(name = "state_id", nullable = false, updatable = false)
    private Integer stateId;

    @Column(name = "kill_switch_active", nullable = false)
    private boolean killSwitchActive;

    @Column(name = "market_data_healthy", nullable = false)
    private boolean marketDataHealthy;

    @Column(name = "risk_checks_healthy", nullable = false)
    private boolean riskChecksHealthy;

    @Column(name = "updated_by", nullable = false, length = 128)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ExecutionSafetyState() {
    }

    public ExecutionSafetyState(
            Integer stateId,
            boolean killSwitchActive,
            boolean marketDataHealthy,
            boolean riskChecksHealthy,
            String updatedBy,
            Instant updatedAt) {
        this.stateId = stateId;
        this.killSwitchActive = killSwitchActive;
        this.marketDataHealthy = marketDataHealthy;
        this.riskChecksHealthy = riskChecksHealthy;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public boolean isKillSwitchActive() {
        return killSwitchActive;
    }

    public void setKillSwitchActive(boolean killSwitchActive, String actor) {
        this.killSwitchActive = killSwitchActive;
        this.updatedBy = actor;
        this.updatedAt = Instant.now();
    }

    public boolean isMarketDataHealthy() {
        return marketDataHealthy;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setMarketDataHealthy(boolean marketDataHealthy, String actor) {
        this.marketDataHealthy = marketDataHealthy;
        this.updatedBy = actor;
        this.updatedAt = Instant.now();
    }

    public boolean isRiskChecksHealthy() {
        return riskChecksHealthy;
    }

    public void setRiskChecksHealthy(boolean riskChecksHealthy, String actor) {
        this.riskChecksHealthy = riskChecksHealthy;
        this.updatedBy = actor;
        this.updatedAt = Instant.now();
    }
}
