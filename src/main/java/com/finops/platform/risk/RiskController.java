package com.finops.platform.risk;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
    private final com.finops.platform.security.UserManagementService userManagementService;
    private final com.finops.platform.workflow.MakerCheckerService makerCheckerService;

    public RiskController(
            ExposureService exposureService,
            RiskManagementService riskService,
            StressTestEngine stressTestEngine,
            OptionPricingModel optionPricingModel,
            VarBacktester varBacktester,
            com.finops.platform.referencedata.AccountRepository accountRepository,
            com.finops.platform.security.TenantAccessService tenantAccessService,
            com.finops.platform.security.UserManagementService userManagementService,
            com.finops.platform.workflow.MakerCheckerService makerCheckerService) {
        this.exposureService = exposureService;
        this.riskService = riskService;
        this.stressTestEngine = stressTestEngine;
        this.optionPricingModel = optionPricingModel;
        this.varBacktester = varBacktester;
        this.accountRepository = accountRepository;
        this.tenantAccessService = tenantAccessService;
        this.userManagementService = userManagementService;
        this.makerCheckerService = makerCheckerService;
    }

    @PostMapping("/exposure")
    @PreAuthorize("hasAnyRole('TRADER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public ExposureService.AccountRiskSnapshot evaluateExposure(
            @Valid @RequestBody ExposureRequest request, Principal principal) {
        tenantAccessService.assertCanAccessAccount(
                principal != null ? principal.getName() : null, request.accountId());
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
    public List<StressTestEngine.StressResult> runStandardStress(
            @Valid @RequestBody StressRequest request, Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        return stressTestEngine.runStandardSuite(request.grossExposure(), request.netExposure());
    }

    @PostMapping("/options/price")
    @PreAuthorize("hasAnyRole('TRADER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public OptionPricingModel.OptionValuation priceOption(
            @Valid @RequestBody OptionPriceRequest request, Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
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
    public Map<String, Double> impliedVolatility(
            @Valid @RequestBody ImpliedVolRequest request, Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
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
    public VarBacktester.BacktestResult backtest(
            @Valid @RequestBody BacktestRequest request, Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        return varBacktester.backtest(request.realizedLosses(), request.varForecast(), request.confidenceLevel());
    }

    @PostMapping("/overrides/request")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'ADMIN')")
    public com.finops.platform.workflow.ApprovalRequest requestVarOverride(
            @Valid @RequestBody VarOverrideRequest request,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.assertCanAccessAccount(actor, request.accountId());
        String payload = String.format(
                "{\"accountId\":\"%s\",\"durationMinutes\":%d,\"reason\":\"%s\"}",
                request.accountId(), request.durationMinutes(), request.reason().replace("\"", "\\\""));
        return makerCheckerService.submit("RISK_VAR_OVERRIDE", request.accountId(), payload, actor);
    }

    @PostMapping("/overrides/{requestId}/approve")
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'OPS_CHECKER', 'ADMIN')")
    public com.finops.platform.workflow.ApprovalRequest approveVarOverride(
            @org.springframework.web.bind.annotation.PathVariable String requestId,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-MFA-Code", required = false) Integer mfaCode,
            @RequestBody(required = false) Map<String, String> body,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        userManagementService.assertMfaVerified(actor, mfaCode);
        String reason = body != null ? body.getOrDefault("reason", "Approved VaR override") : "Approved VaR override";
        return makerCheckerService.decide(requestId, true, actor, reason);
    }

    @PostMapping("/what-if")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public WhatIfResponse runWhatIf(@Valid @RequestBody WhatIfRequest request) {
        BigDecimal eqFactor = BigDecimal.valueOf(request.equityShockPct()).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_EVEN);
        BigDecimal volFactor = BigDecimal.valueOf(request.volShockPct()).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_EVEN);
        BigDecimal stressedPnl = request.marketValue()
                .multiply(BigDecimal.valueOf(request.beta()))
                .multiply(eqFactor)
                .setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal stressedVar99 = request.baseVar99()
                .multiply(BigDecimal.ONE.add(eqFactor.abs()).add(volFactor.max(BigDecimal.ZERO)))
                .setScale(2, RoundingMode.HALF_EVEN);
        boolean breached = stressedVar99.compareTo(request.maxVar99Limit()) > 0;
        return new WhatIfResponse(request.symbol(), stressedPnl, stressedVar99, breached);
    }

    @PostMapping("/rebalance")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public RebalanceResponse rebalancePortfolio(@Valid @RequestBody RebalanceRequest request) {
        BigDecimal totalValue = request.holdings().stream()
                .map(HoldingInput::marketValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        java.util.List<RebalanceOrder> orders = new java.util.ArrayList<>();
        for (HoldingInput h : request.holdings()) {
            BigDecimal targetValue = totalValue.multiply(BigDecimal.valueOf(h.targetWeightPct()))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_EVEN);
            BigDecimal delta = targetValue.subtract(h.marketValue());
            String action = delta.compareTo(BigDecimal.ZERO) > 0 ? "BUY"
                    : (delta.compareTo(BigDecimal.ZERO) < 0 ? "SELL" : "HOLD");
            orders.add(new RebalanceOrder(h.symbol(), h.marketValue(), targetValue, delta.abs(), action));
        }
        return new RebalanceResponse(totalValue, orders);
    }

    @PostMapping("/fixed-income/analytics")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public FixedIncomeResponse fixedIncomeAnalytics(@Valid @RequestBody FixedIncomeRequest request) {
        double y = request.yieldRate();
        int n = request.yearsToMaturity() * request.frequency();
        double c = (request.faceValue() * request.couponRate()) / request.frequency();
        double r = y / request.frequency();
        double price = 0.0;
        double macWeighted = 0.0;
        double convSum = 0.0;
        for (int t = 1; t <= n; t++) {
            double cf = (t == n) ? (c + request.faceValue()) : c;
            double df = Math.pow(1.0 + r, t);
            double pv = cf / df;
            price += pv;
            macWeighted += (t / (double) request.frequency()) * pv;
            convSum += (t * (t + 1) * pv) / Math.pow(1.0 + r, 2);
        }
        double macaulayDuration = price > 0 ? macWeighted / price : 0.0;
        double modifiedDuration = macaulayDuration / (1.0 + r);
        double convexity = price > 0 ? convSum / (price * request.frequency() * request.frequency()) : 0.0;
        return new FixedIncomeResponse(
                BigDecimal.valueOf(price).setScale(4, RoundingMode.HALF_EVEN),
                BigDecimal.valueOf(macaulayDuration).setScale(4, RoundingMode.HALF_EVEN),
                BigDecimal.valueOf(modifiedDuration).setScale(4, RoundingMode.HALF_EVEN),
                BigDecimal.valueOf(convexity).setScale(4, RoundingMode.HALF_EVEN)
        );
    }

    public record FixedIncomeRequest(double faceValue, double couponRate, double yieldRate, int yearsToMaturity, int frequency) {}
    public record FixedIncomeResponse(BigDecimal price, BigDecimal macaulayDuration, BigDecimal modifiedDuration, BigDecimal convexity) {}

    public record HoldingInput(@NotBlank String symbol, @NotNull BigDecimal marketValue, double targetWeightPct) {}
    public record RebalanceRequest(@NotNull java.util.List<HoldingInput> holdings) {}
    public record RebalanceOrder(String symbol, BigDecimal currentValue, BigDecimal targetValue, BigDecimal tradeNotional, String action) {}
    public record RebalanceResponse(BigDecimal totalPortfolioValue, java.util.List<RebalanceOrder> orders) {}

    public record WhatIfRequest(
            @NotBlank String symbol,
            @NotNull BigDecimal marketValue,
            double beta,
            @NotNull BigDecimal baseVar99,
            double equityShockPct,
            double volShockPct,
            @NotNull BigDecimal maxVar99Limit) {
    }

    public record WhatIfResponse(
            String symbol,
            BigDecimal stressedPnl,
            BigDecimal stressedVar99,
            boolean breached) {
    }

    public record VarOverrideRequest(
            @NotBlank String accountId,
            @NotBlank String reason,
            int durationMinutes) {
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
