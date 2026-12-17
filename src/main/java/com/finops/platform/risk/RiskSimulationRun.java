package com.finops.platform.risk;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "risk_simulation_runs")
public class RiskSimulationRun {

    @Id
    @Column(name = "run_id", nullable = false, updatable = false, length = 64)
    private String runId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", nullable = false, updatable = false, length = 24)
    private VarMethod method;

    @Column(name = "confidence_level", nullable = false, updatable = false)
    private double confidenceLevel;

    @Column(name = "horizon_days", nullable = false, updatable = false)
    private int horizonDays;

    @Column(name = "random_seed", updatable = false)
    private Long randomSeed;

    @Column(name = "num_paths", updatable = false)
    private Integer numPaths;

    @Column(name = "inputs_hash", nullable = false, updatable = false, length = 64)
    private String inputsHash;

    @Column(name = "formula_version", nullable = false, updatable = false, length = 32)
    private String formulaVersion;

    @Column(name = "var_amount", nullable = false, precision = 24, scale = 4, updatable = false)
    private BigDecimal varAmount;

    @Column(name = "expected_shortfall", nullable = false, precision = 24, scale = 4, updatable = false)
    private BigDecimal expectedShortfall;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Embedded
    private BitemporalTimestamp timestamp;

    @Column(name = "limit_breached", nullable = false)
    private boolean limitBreached;

    @Column(name = "breach_message", length = 500)
    private String breachMessage;

    @Column(name = "daily_volatility")
    private Double dailyVolatility;

    @Column(name = "returns_csv", length = 4000)
    private String returnsCsv;

    @Column(name = "instrument_returns_json", length = 8000)
    private String instrumentReturnsJson;

    protected RiskSimulationRun() {
    }

    public RiskSimulationRun(
            String runId,
            String accountId,
            VarMethod method,
            double confidenceLevel,
            int horizonDays,
            Long randomSeed,
            Integer numPaths,
            String inputsHash,
            String formulaVersion,
            BigDecimal varAmount,
            BigDecimal expectedShortfall,
            String currency,
            BitemporalTimestamp timestamp) {
        this.runId = runId;
        this.accountId = accountId;
        this.method = method;
        this.confidenceLevel = confidenceLevel;
        this.horizonDays = horizonDays;
        this.randomSeed = randomSeed;
        this.numPaths = numPaths;
        this.inputsHash = inputsHash;
        this.formulaVersion = formulaVersion;
        this.varAmount = varAmount;
        this.expectedShortfall = expectedShortfall;
        this.currency = currency;
        this.timestamp = timestamp;
    }

    public String getRunId() {
        return runId;
    }

    public String getAccountId() {
        return accountId;
    }

    public VarMethod getMethod() {
        return method;
    }

    public double getConfidenceLevel() {
        return confidenceLevel;
    }

    public int getHorizonDays() {
        return horizonDays;
    }

    public Long getRandomSeed() {
        return randomSeed;
    }

    public Integer getNumPaths() {
        return numPaths;
    }

    public String getInputsHash() {
        return inputsHash;
    }

    public String getFormulaVersion() {
        return formulaVersion;
    }

    public BigDecimal getVarAmount() {
        return varAmount;
    }

    public BigDecimal getExpectedShortfall() {
        return expectedShortfall;
    }

    public String getCurrency() {
        return currency;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public boolean isLimitBreached() {
        return limitBreached;
    }

    public String getBreachMessage() {
        return breachMessage;
    }

    public void markLimitBreached(String message) {
        this.limitBreached = true;
        this.breachMessage = message;
    }

    public Double getDailyVolatility() {
        return dailyVolatility;
    }

    public String getReturnsCsv() {
        return returnsCsv;
    }

    public void setModelInputs(double dailyVolatility, String returnsCsv) {
        this.dailyVolatility = dailyVolatility;
        this.returnsCsv = returnsCsv;
    }

    public String getInstrumentReturnsJson() {
        return instrumentReturnsJson;
    }

    public void setInstrumentReturnsJson(String instrumentReturnsJson) {
        this.instrumentReturnsJson = instrumentReturnsJson;
    }
}
