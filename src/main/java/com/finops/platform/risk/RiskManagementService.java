package com.finops.platform.risk;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates repeatable VaR/ES simulation runs, storing random seeds and input hashes for full auditability.
 */
@Service
public class RiskManagementService {

    public static final String FORMULA_VERSION = "RISK_VAR_V1";

    private final VarEngine varEngine;
    private final VolatilityAndCorrelationModel volModel;
    private final RiskSimulationRunRepository runRepository;
    private final RiskLimitRepository limitRepository;
    private final AuditLogService auditLogService;

    public RiskManagementService(
            VarEngine varEngine,
            VolatilityAndCorrelationModel volModel,
            RiskSimulationRunRepository runRepository,
            RiskLimitRepository limitRepository,
            AuditLogService auditLogService) {
        this.varEngine = varEngine;
        this.volModel = volModel;
        this.runRepository = runRepository;
        this.limitRepository = limitRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public RiskSimulationRun runAndPersistVar(
            String accountId,
            VarMethod method,
            double portfolioValue,
            double[] historicalReturns,
            double confidenceLevel,
            int horizonDays,
            Long randomSeed,
            Integer numPaths,
            String currency,
            String actor) {

        double dailyVol = volModel.ewmaVolatility(historicalReturns, VolatilityAndCorrelationModel.DEFAULT_EWMA_LAMBDA);
        VarEngine.VarResult result = switch (method) {
            case HISTORICAL -> varEngine.historical(portfolioValue, historicalReturns, confidenceLevel, horizonDays);
            case PARAMETRIC -> varEngine.parametric(portfolioValue, dailyVol, confidenceLevel, horizonDays);
            case MONTE_CARLO -> {
                long seed = randomSeed != null ? randomSeed : 42L;
                int paths = numPaths != null ? numPaths : 10_000;
                yield varEngine.monteCarlo(portfolioValue, dailyVol, confidenceLevel, horizonDays, seed, paths);
            }
        };

        String inputSignature = String.join("|",
                accountId,
                method.name(),
                Double.toString(portfolioValue),
                Double.toString(confidenceLevel),
                Integer.toString(horizonDays),
                String.valueOf(randomSeed),
                String.valueOf(numPaths),
                Arrays.toString(historicalReturns));
        String inputsHash = AuditLogService.sha256(inputSignature);

        Instant now = Instant.now();
        RiskSimulationRun run = new RiskSimulationRun(
                UUID.randomUUID().toString(),
                accountId,
                method,
                confidenceLevel,
                horizonDays,
                method == VarMethod.MONTE_CARLO ? (randomSeed != null ? randomSeed : 42L) : null,
                method == VarMethod.MONTE_CARLO ? (numPaths != null ? numPaths : 10_000) : null,
                inputsHash,
                FORMULA_VERSION,
                DecimalRules.scaleMoney(BigDecimal.valueOf(result.var()), DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "var"),
                DecimalRules.scaleMoney(BigDecimal.valueOf(result.expectedShortfall()), DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "es"),
                currency,
                new BitemporalTimestamp(now, now));

        RiskSimulationRun saved = runRepository.save(run);
        auditLogService.record(actor, "RISK_VAR_SIMULATED", "RISK_SIMULATION", saved.getRunId(), inputsHash, now);

        limitRepository.findTopByAccountIdOrderByTimestampRecordedTimeDesc(accountId).ifPresent(limit -> {
            if (saved.getVarAmount().compareTo(limit.getMaxVar99()) > 0) {
                auditLogService.record(actor, "RISK_VAR_LIMIT_BREACHED", "RISK_LIMIT", limit.getLimitId(),
                        saved.getVarAmount() + " > " + limit.getMaxVar99(), now);
            }
        });
        return saved;
    }
}
