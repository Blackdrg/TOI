package com.finops.platform.audit;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    private final AuditLogService auditLogService;

    public AuditController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'OPS_CHECKER', 'ADMIN')")
    public List<AuditEvent> listAuditEvents() {
        return auditLogService.listAll();
    }

    @GetMapping("/verify")
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'OPS_CHECKER', 'ADMIN')")
    public AuditLogService.ChainVerificationResult verifyChain() {
        return auditLogService.verifyChain();
    }
}
