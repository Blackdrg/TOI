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
    private final String schedulerActor;

    public ReconciliationEscalationScheduler(
            ReconciliationEngineService engineService,
            @Value("${finops.reconciliation.escalation-owner:ops_checker}") String escalationOwner,
            @Value("${finops.scheduler.actor:svc_scheduler}") String schedulerActor) {
        this.engineService = engineService;
        this.escalationOwner = escalationOwner;
        this.schedulerActor = schedulerActor;
    }

    @Scheduled(fixedDelayString = "${finops.reconciliation.escalation-interval-ms:300000}")
    public int escalateOverdueExceptions() {
        return engineService.escalateOverdue(Instant.now(), escalationOwner, schedulerActor);
    }
}
