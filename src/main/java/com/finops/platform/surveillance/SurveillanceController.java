package com.finops.platform.surveillance;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.security.Principal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/surveillance")
public class SurveillanceController {

    private final SurveillanceService surveillanceService;

    public SurveillanceController(SurveillanceService surveillanceService) {
        this.surveillanceService = surveillanceService;
    }

    @PostMapping("/rules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public SurveillanceRuleVersion createRule(@Valid @RequestBody CreateRuleRequest request, Principal principal) {
        return surveillanceService.createRuleVersion(
                request.ruleType(), request.versionNumber(), request.thresholdJson(), principal.getName());
    }

    @PostMapping("/rules/{ruleVersionId}/approve")
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'ADMIN')")
    public SurveillanceRuleVersion approveRule(@PathVariable String ruleVersionId, Principal principal) {
        return surveillanceService.approveRuleVersion(ruleVersionId, principal.getName());
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public SurveillanceOrderEvent ingestEvent(
            @Valid @RequestBody SurveillanceDetector.OrderEvent event, Principal principal) {
        return surveillanceService.ingestOrderEvent(event, principal.getName());
    }

    @PostMapping("/scan")
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'OPS_MAKER', 'ADMIN')")
    public List<SurveillanceCase> scan(@Valid @RequestBody ScanRequest request, Principal principal) {
        return surveillanceService.runSurveillance(
                request.events(),
                request.historicalVolumes(),
                request.marketCloseUtc(),
                request.unusualVolumeZThreshold() != null ? request.unusualVolumeZThreshold() : 3.0,
                principal.getName());
    }

    @PostMapping("/cases/{caseId}/decide")
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'ADMIN')")
    public SurveillanceCase decideCase(
            @PathVariable String caseId,
            @Valid @RequestBody DecideCaseRequest request,
            Principal principal) {
        return surveillanceService.decideCase(
                caseId, request.status(), request.truePositive(), request.notes(), principal.getName());
    }

    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'ADMIN')")
    public SurveillanceService.SurveillanceMetrics metrics(@RequestParam int totalRealCases) {
        return surveillanceService.computeMetrics(totalRealCases);
    }

    @GetMapping("/reports")
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'ADMIN')")
    public SurveillanceService.RegulatoryReport report(
            @RequestParam String jurisdiction,
            @RequestParam Instant from,
            @RequestParam Instant to) {
        return surveillanceService.generateRegulatoryReport(jurisdiction, from, to);
    }

    public record CreateRuleRequest(
            @NotNull SurveillanceRuleType ruleType,
            int versionNumber,
            @NotBlank String thresholdJson) {
    }

    public record ScanRequest(
            @NotEmpty List<SurveillanceDetector.OrderEvent> events,
            List<Double> historicalVolumes,
            LocalTime marketCloseUtc,
            Double unusualVolumeZThreshold) {
    }

    public record DecideCaseRequest(
            @NotNull CaseStatus status,
            boolean truePositive,
            @NotBlank String notes) {
    }
}
