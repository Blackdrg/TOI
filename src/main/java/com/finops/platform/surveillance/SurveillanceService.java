package com.finops.platform.surveillance;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.security.TenantAccessService;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SurveillanceService {

    private final SurveillanceRuleVersionRepository ruleRepository;
    private final SurveillanceCaseRepository caseRepository;
    private final SurveillanceOrderEventRepository orderEventRepository;
    private final SurveillanceDetector detector;
    private final OrderBookReplayBuilder bookReplayBuilder;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;
    private final TenantAccessService tenantAccessService;

    public SurveillanceService(
            SurveillanceRuleVersionRepository ruleRepository,
            SurveillanceCaseRepository caseRepository,
            SurveillanceOrderEventRepository orderEventRepository,
            SurveillanceDetector detector,
            OrderBookReplayBuilder bookReplayBuilder,
            AuditLogService auditLogService,
            ObjectMapper objectMapper,
            TenantAccessService tenantAccessService) {
        this.ruleRepository = ruleRepository;
        this.caseRepository = caseRepository;
        this.orderEventRepository = orderEventRepository;
        this.detector = detector;
        this.bookReplayBuilder = bookReplayBuilder;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
        this.tenantAccessService = tenantAccessService;
    }

    @Transactional
    public SurveillanceOrderEvent ingestOrderEvent(SurveillanceDetector.OrderEvent event, String actor) {
        tenantAccessService.assertCanAccessAccount(actor, event.accountId());
        SurveillanceOrderEvent entity = new SurveillanceOrderEvent(
                event.orderId(),
                event.accountId(),
                event.instrumentId(),
                event.traderId(),
                event.side(),
                event.quantity(),
                event.price(),
                event.eventType(),
                event.isClientOrder(),
                new BitemporalTimestamp(event.eventTime(), Instant.now()));
        SurveillanceOrderEvent saved = orderEventRepository.save(entity);
        auditLogService.record(actor, "SURVEILLANCE_EVENT_INGESTED", "ORDER_EVENT",
                String.valueOf(saved.getSeqId()), event.orderId() + "|" + event.eventType(), event.eventTime());
        return saved;
    }

    @Transactional
    public List<SurveillanceCase> scanPendingOrderEvents(
            List<Double> historicalVolumes,
            LocalTime marketCloseUtc,
            double unusualVolumeZThreshold,
            String actor) {
        tenantAccessService.assertCanAccessAllTenants(actor);
        List<SurveillanceOrderEvent> pending = orderEventRepository.findByProcessedFalseOrderByTimestampEventTimeAsc();
        if (pending.isEmpty()) {
            return List.of();
        }
        List<SurveillanceDetector.OrderEvent> events = pending.stream()
                .map(SurveillanceOrderEvent::toDetectorEvent)
                .toList();
        List<SurveillanceCase> cases = runSurveillance(
                events, historicalVolumes, marketCloseUtc, unusualVolumeZThreshold, actor);
        for (SurveillanceOrderEvent e : pending) {
            e.markProcessed();
            orderEventRepository.save(e);
        }
        return cases;
    }

    @Transactional
    public SurveillanceRuleVersion createRuleVersion(
            SurveillanceRuleType ruleType, int versionNumber, String thresholdJson, String createdBy) {
        Instant now = Instant.now();
        SurveillanceRuleVersion rule = new SurveillanceRuleVersion(
                UUID.randomUUID().toString(),
                ruleType,
                versionNumber,
                thresholdJson,
                createdBy,
                new BitemporalTimestamp(now, now));
        SurveillanceRuleVersion saved = ruleRepository.save(rule);
        auditLogService.record(createdBy, "SURVEILLANCE_RULE_CREATED", "SURVEILLANCE_RULE",
                saved.getRuleVersionId(), thresholdJson, now);
        return saved;
    }

    @Transactional
    public SurveillanceRuleVersion approveRuleVersion(String ruleVersionId, String approver) {
        SurveillanceRuleVersion rule = ruleRepository.findById(ruleVersionId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown rule version: " + ruleVersionId));
        rule.approve(approver);
        SurveillanceRuleVersion saved = ruleRepository.save(rule);
        auditLogService.record(approver, "SURVEILLANCE_RULE_APPROVED", "SURVEILLANCE_RULE",
                saved.getRuleVersionId(), "v" + saved.getVersionNumber(), Instant.now());
        return saved;
    }

    @Transactional
    public List<SurveillanceCase> runSurveillance(
            List<SurveillanceDetector.OrderEvent> events,
            List<Double> historicalVolumes,
            LocalTime marketCloseUtc,
            double unusualVolumeZThreshold,
            String actor) {
        for (var ev : events) {
            tenantAccessService.assertCanAccessAccount(actor, ev.accountId());
        }
        Instant now = Instant.now();
        List<SurveillanceDetector.DetectedAlert> alerts = detector.evaluateOrderStream(
                events, historicalVolumes, marketCloseUtc, unusualVolumeZThreshold);

        List<SurveillanceCase> created = new ArrayList<>();
        for (var alert : alerts) {
            String ruleVersionId = ruleRepository
                    .findTopByRuleTypeAndStatusOrderByVersionNumberDesc(alert.alertType(), RuleStatus.APPROVED)
                    .map(SurveillanceRuleVersion::getRuleVersionId)
                    .orElse("DEFAULT_V1");

            String replayJson = toJson(bookReplayBuilder.replay(alert.replayEvents()));
            String evidenceJson = toJson(alert.evidenceSummary());

            SurveillanceCase c = caseRepository.save(new SurveillanceCase(
                    UUID.randomUUID().toString(),
                    alert.alertType(),
                    ruleVersionId,
                    alert.accountId(),
                    alert.instrumentId(),
                    alert.traderId(),
                    alert.severity(),
                    truncate(evidenceJson, 4000),
                    truncate(replayJson, 4000),
                    new BitemporalTimestamp(now, now)));
            created.add(c);

            auditLogService.record(actor, "SURVEILLANCE_ALERT_OPENED", "SURVEILLANCE_CASE",
                    c.getCaseId(), alert.alertType().name(), now);
        }
        return created;
    }

    @Transactional
    public SurveillanceCase decideCase(
            String caseId, CaseStatus status, boolean truePositive, String notes, String decidedBy) {
        SurveillanceCase c = caseRepository.findById(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown surveillance case: " + caseId));
        tenantAccessService.assertCanAccessAccount(decidedBy, c.getAccountId());
        c.decide(status, truePositive, notes, decidedBy);
        SurveillanceCase saved = caseRepository.save(c);
        auditLogService.record(decidedBy, "SURVEILLANCE_CASE_DECIDED", "SURVEILLANCE_CASE",
                caseId, status.name() + "|tp=" + truePositive, Instant.now());
        return saved;
    }

    @Transactional(readOnly = true)
    public SurveillanceMetrics computeMetrics(int totalRealCasesInBenchmark) {
        List<SurveillanceCase> all = caseRepository.findAll();
        long decided = all.stream().filter(c -> c.getTruePositive() != null).count();
        long truePositives = all.stream().filter(c -> Boolean.TRUE.equals(c.getTruePositive())).count();
        double precision = decided == 0 ? 0.0 : (double) truePositives / decided;
        double recall = totalRealCasesInBenchmark <= 0 ? 0.0 : (double) truePositives / totalRealCasesInBenchmark;
        return new SurveillanceMetrics(all.size(), decided, truePositives, precision, recall);
    }

    /**
     * Evaluates precision and recall directly against a labelled benchmark of positive & negative scenarios.
     */
    public SurveillanceMetrics evaluateLabeledBenchmark(
            List<LabeledScenario> scenarios, LocalTime marketCloseUtc, double unusualVolumeZThreshold) {
        int totalAlerts = 0;
        long trueAlerts = 0;
        long realAbuseScenarios = scenarios.stream().filter(LabeledScenario::isAbuse).count();

        for (LabeledScenario scenario : scenarios) {
            var alerts = detector.evaluateOrderStream(
                    scenario.events(), scenario.historicalVolumes(), marketCloseUtc, unusualVolumeZThreshold);
            boolean triggered = alerts.stream().anyMatch(a -> a.alertType() == scenario.expectedRule());
            if (triggered) {
                totalAlerts++;
                if (scenario.isAbuse()) {
                    trueAlerts++;
                }
            }
        }
        double precision = totalAlerts == 0 ? 1.0 : (double) trueAlerts / totalAlerts;
        double recall = realAbuseScenarios == 0 ? 1.0 : (double) trueAlerts / realAbuseScenarios;
        return new SurveillanceMetrics(totalAlerts, totalAlerts, trueAlerts, precision, recall);
    }

    public record LabeledScenario(
            String name,
            SurveillanceRuleType expectedRule,
            boolean isAbuse,
            List<SurveillanceDetector.OrderEvent> events,
            List<Double> historicalVolumes) {
    }

    @Transactional(readOnly = true)
    public RegulatoryReport generateRegulatoryReport(String jurisdiction, Instant from, Instant to) {
        List<SurveillanceCase> reportable = caseRepository.findByTimestampEventTimeBetween(from, to).stream()
                .filter(c -> c.getStatus() == CaseStatus.CONFIRMED_ABUSE || c.getStatus() == CaseStatus.ESCALATED_SAR)
                .toList();
        return new RegulatoryReport(
                UUID.randomUUID().toString(),
                jurisdiction,
                from,
                to,
                reportable.size(),
                reportable.stream().map(SurveillanceCase::getCaseId).toList(),
                Instant.now());
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException e) {
            return String.valueOf(value);
        }
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    public record SurveillanceMetrics(
            int totalAlerts,
            long decidedAlerts,
            long trueAlerts,
            double precision,
            double recall) {
    }

    public record RegulatoryReport(
            String reportId,
            String jurisdiction,
            Instant periodFrom,
            Instant periodTo,
            int reportableCaseCount,
            List<String> caseIds,
            Instant generatedAt) {
    }
}
