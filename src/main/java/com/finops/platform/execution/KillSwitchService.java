package com.finops.platform.execution;

import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Global kill switch and safe-mode gate backed by PostgreSQL persistence so state survives restarts.
 */
@Service
public class KillSwitchService {

    private final AtomicBoolean killSwitchActive = new AtomicBoolean(false);
    private final AtomicBoolean marketDataHealthy = new AtomicBoolean(true);
    private final AtomicBoolean riskChecksHealthy = new AtomicBoolean(true);
    private final AtomicReference<String> activatedBy = new AtomicReference<>(null);
    private final ExecutionSafetyStateRepository stateRepository;

    public KillSwitchService() {
        this.stateRepository = null;
    }

    @Autowired
    public KillSwitchService(ExecutionSafetyStateRepository stateRepository) {
        this.stateRepository = stateRepository;
    }

    @PostConstruct
    void loadPersistedState() {
        if (stateRepository != null) {
            stateRepository.findById(1).ifPresent(s -> {
                killSwitchActive.set(s.isKillSwitchActive());
                marketDataHealthy.set(s.isMarketDataHealthy());
                riskChecksHealthy.set(s.isRiskChecksHealthy());
                if (s.isKillSwitchActive()) {
                    activatedBy.set(s.getUpdatedBy());
                }
            });
        }
    }

    @Transactional
    public void activateKillSwitch() {
        activateKillSwitch("system");
    }

    @Transactional
    public void activateKillSwitch(String actor) {
        killSwitchActive.set(true);
        activatedBy.set(actor);
        persist(s -> s.setKillSwitchActive(true, actor != null ? actor : "system"));
    }

    @Transactional
    public void resetKillSwitch() {
        killSwitchActive.set(false);
        activatedBy.set(null);
        persist(s -> s.setKillSwitchActive(false, "system_reset"));
    }

    @Transactional
    public void resetKillSwitch(String actor) {
        String prevActivator = activatedBy.get();
        if (actor == null || actor.isBlank()) {
            throw new AccessDeniedException("Authenticated approver required to reset kill switch");
        }
        if (prevActivator != null && prevActivator.equalsIgnoreCase(actor)) {
            throw new AccessDeniedException(
                    "Kill switch reset requires a different approver than the activator (" + actor + ")");
        }
        killSwitchActive.set(false);
        activatedBy.set(null);
        persist(s -> s.setKillSwitchActive(false, actor));
    }

    @Transactional
    public void setMarketDataHealthy(boolean healthy) {
        marketDataHealthy.set(healthy);
        persist(s -> s.setMarketDataHealthy(healthy, "system"));
    }

    @Transactional
    public void setRiskChecksHealthy(boolean healthy) {
        riskChecksHealthy.set(healthy);
        persist(s -> s.setRiskChecksHealthy(healthy, "system"));
    }

    public boolean isOrderSubmissionAllowed() {
        return !killSwitchActive.get() && marketDataHealthy.get() && riskChecksHealthy.get();
    }

    public Status status() {
        return new Status(killSwitchActive.get(), marketDataHealthy.get(), riskChecksHealthy.get(), isOrderSubmissionAllowed());
    }

    private void persist(java.util.function.Consumer<ExecutionSafetyState> mutator) {
        if (stateRepository == null) {
            return;
        }
        ExecutionSafetyState state = stateRepository.findById(1)
                .orElseGet(() -> new ExecutionSafetyState(1, false, true, true, "system", Instant.now()));
        mutator.accept(state);
        stateRepository.save(state);
    }

    public record Status(boolean killSwitchActive, boolean marketDataHealthy, boolean riskChecksHealthy, boolean ordersAllowed) {
    }
}
