package com.finops.platform.risk;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.common.MissingDataException;
import com.finops.platform.security.TenantAccessService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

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
    private final RiskVarOverrideRepository overrideRepository;
    private final AuditLogService auditLogService;
    private final TenantAccessService tenantAccessService;
    private final ObjectMapper objectMapper;

    public RiskManagementService(
            VarEngine varEngine,
            VolatilityAndCorrelationModel volModel,
            RiskSimulationRunRepository runRepository,
            RiskLimitRepository limitRepository,
            RiskVarOverrideRepository overrideRepository,
            AuditLogService auditLogService,
            TenantAccessService tenantAccessService,
            ObjectMapper objectMapper) {
        this.varEngine = varEngine;
        this.volModel = volModel;
        this.runRepository = runRepository;
        this.limitRepository = limitRepository;
        this.overrideRepository = overrideRepository;
        this.auditLogService = auditLogService;
        this.tenantAccessService = tenantAccessService;
        this.objectMapper = objectMapper;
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
        return runAndPersistVar(accountId, method, portfolioValue, historicalReturns,
                null, confidenceLevel, horizonDays, randomSeed, numPaths, currency, actor);
    }

    @Transactional
    public RiskSimulationRun runAndPersistVar(
            String accountId,
            VarMethod method,
            double portfolioValue,
            double[] historicalReturns,
            Map<String, double[]> returnsByInstrument,
            double confidenceLevel,
            int horizonDays,
            Long randomSeed,
            Integer numPaths,
            String currency,
            String actor) {
        tenantAccessService.assertCanAccessAccount(actor, accountId);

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

        run.setModelInputs(dailyVol, Arrays.stream(historicalReturns)
                .mapToObj(Double::toString)
                .collect(Collectors.joining(",")));
        if (returnsByInstrument != null && !returnsByInstrument.isEmpty()) {
            run.setInstrumentReturnsJson(objectMapper.writeValueAsString(returnsByInstrument));
        }

        limitRepository.findTopByAccountIdOrderByTimestampRecordedTimeDesc(accountId).ifPresent(limit -> {
            if (run.getVarAmount().compareTo(limit.getMaxVar99()) > 0) {
                String msg = "VAR_LIMIT_BREACHED: " + run.getVarAmount() + " > " + limit.getMaxVar99();
                run.markLimitBreached(msg);
                auditLogService.record(actor, "RISK_VAR_LIMIT_BREACHED", "RISK_LIMIT", limit.getLimitId(),
                        run.getVarAmount() + " > " + limit.getMaxVar99(), now);
            }
        });

        RiskSimulationRun saved = runRepository.save(run);
        auditLogService.record(actor, "RISK_VAR_SIMULATED", "RISK_SIMULATION", saved.getRunId(), inputsHash, now);
        return saved;
    }

    @Transactional(readOnly = true)
    public boolean isVarBreachBlocking(String accountId, Instant asOf) {
        var latestRunOpt = runRepository.findTopByAccountIdOrderByTimestampRecordedTimeDesc(accountId);
        if (latestRunOpt.isEmpty() || !latestRunOpt.get().isLimitBreached()) {
            return false;
        }
        return overrideRepository.findTopByAccountIdAndExpiresAtAfterOrderByTimestampRecordedTimeDesc(accountId, asOf)
                .isEmpty();
    }

    @Transactional(readOnly = true)
    public java.util.Optional<BigDecimal> tryCalculateProjectedVar(String accountId, BigDecimal portfolioValue) {
        var latestOpt = runRepository.findTopByAccountIdOrderByTimestampRecordedTimeDesc(accountId);
        if (latestOpt.isEmpty()) {
            return java.util.Optional.empty();
        }
        RiskSimulationRun latest = latestOpt.get();
        if (latest.getReturnsCsv() == null || latest.getReturnsCsv().isBlank()
                || latest.getDailyVolatility() == null
                || !Double.isFinite(latest.getDailyVolatility())
                || latest.getDailyVolatility() <= 0.0) {
            return java.util.Optional.empty();
        }
        double[] returns;
        try {
            returns = Arrays.stream(latest.getReturnsCsv().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .mapToDouble(Double::parseDouble)
                    .toArray();
        } catch (NumberFormatException ex) {
            return java.util.Optional.empty();
        }
        if (returns.length < 2) {
            return java.util.Optional.empty();
        }
        if (portfolioValue == null || portfolioValue.compareTo(BigDecimal.ZERO) <= 0) {
            return java.util.Optional.of(
                    BigDecimal.ZERO.setScale(DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING));
        }
        double pv = portfolioValue.doubleValue();
        VarEngine.VarResult res = switch (latest.getMethod()) {
            case HISTORICAL -> varEngine.historical(pv, returns, latest.getConfidenceLevel(), latest.getHorizonDays());
            case PARAMETRIC -> varEngine.parametric(
                    pv, latest.getDailyVolatility(), latest.getConfidenceLevel(), latest.getHorizonDays());
            case MONTE_CARLO -> varEngine.monteCarlo(
                    pv, latest.getDailyVolatility(), latest.getConfidenceLevel(), latest.getHorizonDays(),
                    latest.getRandomSeed() != null ? latest.getRandomSeed() : 42L,
                    latest.getNumPaths() != null ? latest.getNumPaths() : 10_000);
        };
        if (!Double.isFinite(res.var())) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(DecimalRules.scaleMoney(
                BigDecimal.valueOf(res.var()), DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "projectedVar"));
    }

    @Transactional(readOnly = true)
    public BigDecimal calculateProjectedVar(String accountId, BigDecimal portfolioValue) {
        return tryCalculateProjectedVar(accountId, portfolioValue)
                .orElseThrow(() -> new MissingDataException("Cannot calculate projected VaR for account: " + accountId));
    }

    @Transactional(readOnly = true)
    public Optional<BigDecimal> tryCalculateCorrelatedPortfolioVar(
            String accountId, Map<String, BigDecimal> marketValuesByInstrument) {
        List<Map.Entry<String, BigDecimal>> active = marketValuesByInstrument.entrySet().stream()
                .filter(e -> e.getValue() != null && e.getValue().compareTo(BigDecimal.ZERO) != 0)
                .toList();
        if (active.isEmpty()) {
            return Optional.of(BigDecimal.ZERO.setScale(DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING));
        }
        var latestOpt = runRepository.findTopByAccountIdOrderByTimestampRecordedTimeDesc(accountId);
        if (latestOpt.isEmpty()) {
            return Optional.empty();
        }
        RiskSimulationRun latest = latestOpt.get();
        if (active.size() == 1) {
            return tryCalculateProjectedVar(accountId, active.getFirst().getValue().abs());
        }
        if (latest.getInstrumentReturnsJson() == null || latest.getInstrumentReturnsJson().isBlank()) {
            return Optional.empty();
        }
        Map<String, double[]> returnsMap;
        try {
            returnsMap = objectMapper.readValue(latest.getInstrumentReturnsJson(), new TypeReference<>() {});
        } catch (Exception ex) {
            return Optional.empty();
        }
        int m = active.size();
        double[] positionValues = new double[m];
        double[] dailyVols = new double[m];
        double[][] assetReturns = new double[m][];
        int minLen = Integer.MAX_VALUE;
        for (int i = 0; i < m; i++) {
            String instId = active.get(i).getKey();
            double[] r = returnsMap.get(instId);
            if (r == null || r.length < 3) {
                return Optional.empty();
            }
            minLen = Math.min(minLen, r.length);
            positionValues[i] = active.get(i).getValue().doubleValue();
            dailyVols[i] = volModel.ewmaVolatility(r, VolatilityAndCorrelationModel.DEFAULT_EWMA_LAMBDA);
            assetReturns[i] = r;
        }
        double[][] aligned = new double[m][minLen];
        for (int i = 0; i < m; i++) {
            System.arraycopy(assetReturns[i], assetReturns[i].length - minLen, aligned[i], 0, minLen);
        }
        double[][] corrMatrix = volModel.autoShrinkageCorrelation(aligned);
        long seed = latest.getRandomSeed() != null ? latest.getRandomSeed() : 42L;
        int paths = latest.getNumPaths() != null ? latest.getNumPaths() : 10_000;
        VarEngine.VarResult res = varEngine.correlatedMonteCarlo(
                positionValues, dailyVols, corrMatrix, latest.getConfidenceLevel(), latest.getHorizonDays(), seed, paths);
        if (!Double.isFinite(res.var())) {
            return Optional.empty();
        }
        return Optional.of(DecimalRules.scaleMoney(
                BigDecimal.valueOf(res.var()), DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "correlatedVar"));
    }

    @Transactional
    public RiskVarOverride grantVarOverride(
            String accountId, String requestedBy, String approvedBy, String reason, int durationMinutes) {
        tenantAccessService.assertCanAccessAccount(approvedBy, accountId);
        if (requestedBy == null || requestedBy.isBlank()) {
            throw new IllegalArgumentException("requestedBy is required");
        }
        if (requestedBy.equalsIgnoreCase(approvedBy)) {
            throw new IllegalArgumentException("Requester and approver must be different users (four-eyes violation)");
        }
        if (durationMinutes <= 0 || durationMinutes > 1440) {
            throw new IllegalArgumentException("durationMinutes must be between 1 and 1440");
        }
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(durationMinutes * 60L);
        RiskVarOverride override = overrideRepository.save(new RiskVarOverride(
                UUID.randomUUID().toString(),
                accountId,
                requestedBy,
                approvedBy,
                reason,
                expiresAt,
                new BitemporalTimestamp(now, now)));
        auditLogService.record(approvedBy, "RISK_VAR_OVERRIDE_APPROVED", "RISK_VAR_OVERRIDE",
                override.getOverrideId(), accountId + "|expires=" + expiresAt + "|reason=" + reason, now);
        return override;
    }
}
