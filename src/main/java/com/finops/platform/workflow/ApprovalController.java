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

    public ApprovalController(MakerCheckerService makerCheckerService) {
        this.makerCheckerService = makerCheckerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'ADMIN')")
    public ApprovalRequest submit(@Valid @RequestBody SubmitApprovalRequest request, Principal principal) {
        return makerCheckerService.submit(
                request.requestType(),
                request.entityId(),
                request.payload(),
                principal.getName());
    }

    @PostMapping("/{requestId}/decide")
    @PreAuthorize("hasAnyRole('OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public ApprovalRequest decide(
            @PathVariable String requestId,
            @Valid @RequestBody DecideApprovalRequest request,
            Principal principal) {
        return makerCheckerService.decide(requestId, request.approve(), principal.getName(), request.reason());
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
