package com.finops.platform.reconciliation;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Automatically escalates overdue reconciliation exceptions past their SLA deadline.
 */
@Component
public class ReconciliationEscalationScheduler {

    private final ReconciliationEngineService engineService;
    private final String escalationOwner;

    public ReconciliationEscalationScheduler(
            ReconciliationEngineService engineService,
            @Value("${finops.reconciliation.escalation-owner:ops_checker}") String escalationOwner) {
        this.engineService = engineService;
        this.escalationOwner = escalationOwner;
    }

    @Scheduled(fixedDelayString = "${finops.reconciliation.escalation-interval-ms:300000}")
    public int escalateOverdueExceptions() {
        return engineService.escalateOverdue(Instant.now(), escalationOwner, "escalation_scheduler");
    }
}
