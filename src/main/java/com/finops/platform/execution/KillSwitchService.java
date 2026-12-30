package com.finops.platform.execution;

import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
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
    private final ConcurrentHashMap<String, Boolean> tenantKillSwitches = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> tenantActivatedBy = new ConcurrentHashMap<>();
    private final ExecutionSafetyStateRepository stateRepository;
    private final TenantKillSwitchRepository tenantRepository;

    public KillSwitchService() {
        this.stateRepository = null;
        this.tenantRepository = null;
    }

    public KillSwitchService(ExecutionSafetyStateRepository stateRepository) {
        this.stateRepository = stateRepository;
        this.tenantRepository = null;
    }

    @Autowired
    public KillSwitchService(
            ExecutionSafetyStateRepository stateRepository,
            TenantKillSwitchRepository tenantRepository) {
        this.stateRepository = stateRepository;
        this.tenantRepository = tenantRepository;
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
        if (tenantRepository != null) {
            tenantRepository.findAll().forEach(t -> {
                tenantKillSwitches.put(t.getTenantId(), t.isKillSwitchActive());
                if (t.isKillSwitchActive()) {
                    tenantActivatedBy.put(t.getTenantId(), t.getUpdatedBy());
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
        tenantKillSwitches.clear();
        tenantActivatedBy.clear();
        if (tenantRepository != null) {
            tenantRepository.findAll().forEach(t -> {
                t.setKillSwitchActive(false, "system_reset");
                tenantRepository.save(t);
            });
        }
        persist(s -> s.setKillSwitchActive(false, "system_reset"));
    }

    @Transactional
    public void activateForTenant(String tenantId, String actor) {
        tenantKillSwitches.put(tenantId, true);
        tenantActivatedBy.put(tenantId, actor);
        if (tenantRepository != null) {
            TenantKillSwitch rec = tenantRepository.findById(tenantId)
                    .orElseGet(() -> new TenantKillSwitch(tenantId, true, actor, Instant.now()));
            rec.setKillSwitchActive(true, actor);
            tenantRepository.save(rec);
        }
    }

    @Transactional
    public void resetForTenant(String tenantId, String actor) {
        String prev = tenantActivatedBy.get(tenantId);
        if (actor == null || actor.isBlank()) {
            throw new AccessDeniedException("Authenticated approver required to reset kill switch");
        }
        if (prev != null && prev.equalsIgnoreCase(actor)) {
            throw new AccessDeniedException("Kill switch reset requires a different approver than " + actor);
        }
        tenantKillSwitches.put(tenantId, false);
        tenantActivatedBy.remove(tenantId);
        if (tenantRepository != null) {
            tenantRepository.findById(tenantId).ifPresent(rec -> {
                rec.setKillSwitchActive(false, actor);
                tenantRepository.save(rec);
            });
        }
    }

    public boolean isOrderSubmissionAllowedForTenant(String tenantId) {
        boolean tenantHalted = tenantId != null && tenantKillSwitches.getOrDefault(tenantId, false);
        return !killSwitchActive.get() && !tenantHalted && marketDataHealthy.get() && riskChecksHealthy.get();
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

    public boolean isOrderSubmissionAllowed(String tenantId) {
        if (!isOrderSubmissionAllowed()) {
            return false;
        }
        if (tenantId == null || tenantId.isBlank()) {
            return true;
        }
        return !Boolean.TRUE.equals(tenantKillSwitches.get(tenantId));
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
