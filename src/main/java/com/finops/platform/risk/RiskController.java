package com.finops.platform.risk;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/risk")
public class RiskController {

    private final ExposureService exposureService;
    private final RiskManagementService riskService;
    private final StressTestEngine stressTestEngine;
    private final OptionPricingModel optionPricingModel;
    private final VarBacktester varBacktester;
    private final com.finops.platform.referencedata.AccountRepository accountRepository;
    private final com.finops.platform.security.TenantAccessService tenantAccessService;

    public RiskController(
            ExposureService exposureService,
            RiskManagementService riskService,
            StressTestEngine stressTestEngine,
            OptionPricingModel optionPricingModel,
            VarBacktester varBacktester,
            com.finops.platform.referencedata.AccountRepository accountRepository,
            com.finops.platform.security.TenantAccessService tenantAccessService) {
        this.exposureService = exposureService;
        this.riskService = riskService;
        this.stressTestEngine = stressTestEngine;
        this.optionPricingModel = optionPricingModel;
        this.varBacktester = varBacktester;
        this.accountRepository = accountRepository;
        this.tenantAccessService = tenantAccessService;
    }

    @PostMapping("/exposure")
    @PreAuthorize("hasAnyRole('TRADER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public ExposureService.AccountRiskSnapshot evaluateExposure(
            @Valid @RequestBody ExposureRequest request, Principal principal) {
        accountRepository.findById(request.accountId()).ifPresent(acc ->
                tenantAccessService.assertCanAccessTenant(principal.getName(), acc.getTenantId()));
        return exposureService.evaluateAccount(request.accountId(), request.asOf(), request.markPricesByInstrument());
    }

    @PostMapping("/var")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TRADER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public RiskSimulationRun runVar(@Valid @RequestBody VarRequest request, Principal principal) {
        return riskService.runAndPersistVar(
                request.accountId(),
                request.method(),
                request.portfolioValue(),
                request.historicalReturns(),
                request.confidenceLevel(),
                request.horizonDays(),
                request.randomSeed(),
                request.numPaths(),
                request.currency(),
                principal.getName());
    }

    @PostMapping("/stress")
    @PreAuthorize("hasAnyRole('TRADER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<StressTestEngine.StressResult> runStandardStress(@Valid @RequestBody StressRequest request) {
        return stressTestEngine.runStandardSuite(request.grossExposure(), request.netExposure());
    }

    @PostMapping("/options/price")
    @PreAuthorize("hasAnyRole('TRADER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public OptionPricingModel.OptionValuation priceOption(@Valid @RequestBody OptionPriceRequest request) {
        return optionPricingModel.blackScholes(
                request.optionType(),
                request.spot(),
                request.strike(),
                request.timeYears(),
                request.riskFreeRate(),
                request.volatility());
    }

    @PostMapping("/options/implied-vol")
    @PreAuthorize("hasAnyRole('TRADER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public Map<String, Double> impliedVolatility(@Valid @RequestBody ImpliedVolRequest request) {
        double iv = optionPricingModel.impliedVolatility(
                request.optionType(),
                request.marketPrice(),
                request.spot(),
                request.strike(),
                request.timeYears(),
                request.riskFreeRate());
        return Map.of("impliedVolatility", iv);
    }

    @PostMapping("/backtest")
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'ADMIN')")
    public VarBacktester.BacktestResult backtest(@Valid @RequestBody BacktestRequest request) {
        return varBacktester.backtest(request.realizedLosses(), request.varForecast(), request.confidenceLevel());
    }

    public record ExposureRequest(
            @NotBlank String accountId,
            @NotNull Instant asOf,
            @NotEmpty Map<String, BigDecimal> markPricesByInstrument) {
    }

    public record VarRequest(
            @NotBlank String accountId,
            @NotNull VarMethod method,
            double portfolioValue,
            @NotEmpty double[] historicalReturns,
            double confidenceLevel,
            int horizonDays,
            Long randomSeed,
            Integer numPaths,
            @NotBlank String currency) {
    }

    public record StressRequest(double grossExposure, double netExposure) {
    }

    public record OptionPriceRequest(
            @NotNull OptionPricingModel.OptionType optionType,
            double spot,
            double strike,
            double timeYears,
            double riskFreeRate,
            double volatility) {
    }

    public record ImpliedVolRequest(
            @NotNull OptionPricingModel.OptionType optionType,
            double marketPrice,
            double spot,
            double strike,
            double timeYears,
            double riskFreeRate) {
    }

    public record BacktestRequest(
            @NotEmpty double[] realizedLosses,
            double varForecast,
            double confidenceLevel) {
    }
}
