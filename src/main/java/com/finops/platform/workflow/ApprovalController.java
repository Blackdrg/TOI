package com.finops.platform.workflow;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/approvals")
public class ApprovalController {

    private final MakerCheckerService makerCheckerService;
    private final ApprovalRequestRepository approvalRequestRepository;
    private final com.finops.platform.security.UserManagementService userManagementService;
    private final com.finops.platform.security.TenantAccessService tenantAccessService;

    public ApprovalController(
            MakerCheckerService makerCheckerService,
            ApprovalRequestRepository approvalRequestRepository,
            com.finops.platform.security.UserManagementService userManagementService,
            com.finops.platform.security.TenantAccessService tenantAccessService) {
        this.makerCheckerService = makerCheckerService;
        this.approvalRequestRepository = approvalRequestRepository;
        this.userManagementService = userManagementService;
        this.tenantAccessService = tenantAccessService;
    }

    @org.springframework.web.bind.annotation.GetMapping("/pending")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public java.util.List<ApprovalRequest> listPending(Principal principal) {
        var user = tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        if ("ALL".equalsIgnoreCase(user.getTenantId())) {
            return approvalRequestRepository.findByStatusOrderByTimestampRecordedTimeAsc(ApprovalStatus.PENDING);
        }
        return approvalRequestRepository.findByTenantIdAndStatusOrderByTimestampRecordedTimeAsc(
                user.getTenantId(), ApprovalStatus.PENDING);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'ADMIN')")
    public ApprovalRequest submit(@Valid @RequestBody SubmitApprovalRequest request, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        return makerCheckerService.submit(
                request.requestType(),
                request.entityId(),
                request.payload(),
                actor);
    }

    @PostMapping("/{requestId}/decide")
    @PreAuthorize("hasAnyRole('OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public ApprovalRequest decide(
            @PathVariable String requestId,
            @Valid @RequestBody DecideApprovalRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-MFA-Code", required = false) Integer mfaCode,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        userManagementService.assertMfaVerified(actor, mfaCode);
        return makerCheckerService.decide(requestId, request.approve(), actor, request.reason());
    }

    public record SubmitApprovalRequest(
            @NotBlank String requestType,
            @NotBlank String entityId,
            @NotBlank String payload) {
    }

    public record DecideApprovalRequest(
            boolean approve,
            @NotBlank String reason) {
    }
}
