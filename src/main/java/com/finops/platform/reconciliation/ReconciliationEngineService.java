package com.finops.platform.reconciliation;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.ledger.Trade;
import com.finops.platform.ledger.TradeRepository;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.CorporateActionRepository;
import com.finops.platform.security.TenantAccessService;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Layered reconciliation engine:
 * Layer 1: Exact key match
 * Layer 2: Tolerance match (price within 0.5%)
 * Layer 3: One-to-many / many-to-one split-fill aggregation
 * Layer 4: Weighted candidate scoring (>= 0.85)
 * Unmatched/broken items enter the exception queue with fail-risk prediction and penalty estimates.
 */
@Service
public class ReconciliationEngineService {

    private static final BigDecimal PRICE_TOLERANCE_REL = new BigDecimal("0.005");
    private static final Duration DEFAULT_SLA = Duration.ofHours(4);

    private final ExternalConfirmationRepository confirmationRepository;
    private final ReconciliationMatchRepository matchRepository;
    private final ReconciliationExceptionRepository exceptionRepository;
    private final TradeRepository tradeRepository;
    private final CorporateActionRepository corporateActionRepository;
    private final CandidateScorer scorer;
    private final BreakClassifier breakClassifier;
    private final FailRiskPredictor failPredictor;
    private final FailPenaltyCalculator penaltyCalculator;
    private final AuditLogService auditLogService;
    private final TenantAccessService tenantAccessService;
    private final AccountRepository accountRepository;

    public ReconciliationEngineService(
            ExternalConfirmationRepository confirmationRepository,
            ReconciliationMatchRepository matchRepository,
            ReconciliationExceptionRepository exceptionRepository,
            TradeRepository tradeRepository,
            CorporateActionRepository corporateActionRepository,
            CandidateScorer scorer,
            BreakClassifier breakClassifier,
            FailRiskPredictor failPredictor,
            FailPenaltyCalculator penaltyCalculator,
            AuditLogService auditLogService,
            TenantAccessService tenantAccessService,
            AccountRepository accountRepository) {
        this.confirmationRepository = confirmationRepository;
        this.matchRepository = matchRepository;
        this.exceptionRepository = exceptionRepository;
        this.tradeRepository = tradeRepository;
        this.corporateActionRepository = corporateActionRepository;
        this.scorer = scorer;
        this.breakClassifier = breakClassifier;
        this.failPredictor = failPredictor;
        this.penaltyCalculator = penaltyCalculator;
        this.auditLogService = auditLogService;
        this.tenantAccessService = tenantAccessService;
        this.accountRepository = accountRepository;
    }

    @Transactional
    public ExternalConfirmation ingestConfirmation(ExternalConfirmation confirmation, String actor) {
        tenantAccessService.assertCanAccessAccount(actor, confirmation.getAccountId());
        accountRepository.findById(confirmation.getAccountId())
                .ifPresent(acc -> confirmation.setTenantId(acc.getTenantId()));
        ExternalConfirmation saved = confirmationRepository.save(confirmation);
        auditLogService.record(actor, "CONFIRMATION_INGESTED", "EXTERNAL_CONFIRMATION",
                saved.getConfirmationId(), saved.getExternalRef(), saved.getTimestamp().getEventTime());
        return saved;
    }

    @Transactional
    public ReconciliationSummary runReconciliation(String actor) {
        Instant now = Instant.now();
        List<ExternalConfirmation> unmatchedConfs = new ArrayList<>(
                confirmationRepository.findByMatchStatus(MatchStatus.UNMATCHED));
        List<Trade> allTrades = tradeRepository.findAll();

        Set<String> matchedTradeIds = matchRepository.findAll().stream()
                .flatMap(m -> List.of(m.getInternalTradeIds().split(",")).stream())
                .collect(Collectors.toCollection(HashSet::new));

        List<Trade> availableTrades = allTrades.stream()
                .filter(t -> !matchedTradeIds.contains(t.getTradeId()))
                .collect(Collectors.toCollection(ArrayList::new));

        int exactCount = 0;
        int toleranceCount = 0;
        int oneToManyCount = 0;
        int manyToOneCount = 0;
        int scoredCount = 0;
        int exceptionCount = 0;

        // Layer 1: Exact match
        var confIter = unmatchedConfs.iterator();
        while (confIter.hasNext()) {
            ExternalConfirmation conf = confIter.next();
            Trade match = findExact(conf, availableTrades);
            if (match != null) {
                recordMatch(MatchLayer.EXACT, List.of(match), List.of(conf), 1.0, now);
                availableTrades.remove(match);
                confIter.remove();
                exactCount++;
            }
        }

        // Layer 2: Tolerance match (price within 0.5%)
        confIter = unmatchedConfs.iterator();
        while (confIter.hasNext()) {
            ExternalConfirmation conf = confIter.next();
            Trade match = findTolerance(conf, availableTrades);
            if (match != null) {
                recordMatch(MatchLayer.TOLERANCE, List.of(match), List.of(conf), 0.95, now);
                availableTrades.remove(match);
                confIter.remove();
                toleranceCount++;
            }
        }

        // Layer 3: One-to-many (1 internal trade == sum of N external confirmations)
        var tradeIter = availableTrades.iterator();
        while (tradeIter.hasNext()) {
            Trade trade = tradeIter.next();
            List<ExternalConfirmation> group = unmatchedConfs.stream()
                    .filter(c -> sameEconomicKey(trade, c) && trade.getPrice().compareTo(c.getPrice()) == 0)
                    .toList();
            if (group.size() > 1) {
                BigDecimal sumQty = group.stream()
                        .map(ExternalConfirmation::getQuantity)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (sumQty.compareTo(trade.getQuantity()) == 0) {
                    recordMatch(MatchLayer.ONE_TO_MANY, List.of(trade), group, 0.98, now);
                    unmatchedConfs.removeAll(group);
                    tradeIter.remove();
                    oneToManyCount++;
                }
            }
        }

        // Layer 3b: Many-to-one (N internal trades == 1 external confirmation)
        confIter = unmatchedConfs.iterator();
        while (confIter.hasNext()) {
            ExternalConfirmation conf = confIter.next();
            List<Trade> group = availableTrades.stream()
                    .filter(t -> sameEconomicKey(t, conf) && t.getPrice().compareTo(conf.getPrice()) == 0)
                    .toList();
            if (group.size() > 1) {
                BigDecimal sumQty = group.stream()
                        .map(Trade::getQuantity)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (sumQty.compareTo(conf.getQuantity()) == 0) {
                    recordMatch(MatchLayer.MANY_TO_ONE, group, List.of(conf), 0.98, now);
                    availableTrades.removeAll(group);
                    confIter.remove();
                    manyToOneCount++;
                }
            }
        }

        // Layer 4: Scored candidates (>= 0.85)
        confIter = unmatchedConfs.iterator();
        while (confIter.hasNext()) {
            ExternalConfirmation conf = confIter.next();
            Trade bestTrade = null;
            double bestScore = 0.0;
            for (Trade trade : availableTrades) {
                double s = scorer.score(trade, conf);
                if (s > bestScore) {
                    bestScore = s;
                    bestTrade = trade;
                }
            }
            if (bestTrade != null && bestScore >= CandidateScorer.DEFAULT_THRESHOLD) {
                recordMatch(MatchLayer.SCORED, List.of(bestTrade), List.of(conf), bestScore, now);
                availableTrades.remove(bestTrade);
                confIter.remove();
                scoredCount++;
            }
        }

        // Remaining unmatched confirmations -> Exception Queue
        for (ExternalConfirmation conf : unmatchedConfs) {
            Trade closest = findClosestSameSide(conf, availableTrades);
            boolean hasCorpAction = !corporateActionRepository
                    .findByInstrumentIdOrderByExDateAsc(conf.getInstrumentId()).isEmpty();
            BreakType breakType = breakClassifier.classify(closest, conf, hasCorpAction);

            BigDecimal notional = DecimalRules.computeNotional(
                    conf.getQuantity(), conf.getPrice(), 2, DecimalRules.DEFAULT_ROUNDING);
            var prediction = failPredictor.predict(new FailRiskPredictor.FailFeatures(
                    true,
                    conf.getSettlementInstruction() == null || conf.getSettlementInstruction().isBlank(),
                    notional.compareTo(new BigDecimal("1000000")) > 0,
                    true,
                    0.10));
            var penalties = penaltyCalculator.calculate(notional, conf.getCurrency(), 1);

            String suggestedFix = switch (breakType) {
                case MISSING_BOOKING -> "Book missing trade " + conf.getExternalRef() + " after desk verification";
                case PRICE -> "Confirm execution price with " + conf.getCounterpartyId() + " (" + conf.getPrice() + ")";
                case QUANTITY -> "Verify split/partial fill quantity against OMS";
                case TIMING -> "Align settlement date to " + conf.getSettlementDate();
                case CORPORATE_ACTION -> "Apply corporate action factor before matching";
                case SETTLEMENT_INSTRUCTION -> "Request valid SSI from " + conf.getCounterpartyId();
            };

            conf.markException();
            confirmationRepository.save(conf);

            ReconciliationException ex = new ReconciliationException(
                    UUID.randomUUID().toString(),
                    breakType,
                    closest != null ? closest.getTradeId() : null,
                    conf.getConfirmationId(),
                    "ops_maker",
                    now.plus(DEFAULT_SLA),
                    prediction.probability(),
                    String.join("; ", prediction.reasons()),
                    penalties.estimatedPenalty(),
                    penalties.financingCost(),
                    conf.getCurrency(),
                    suggestedFix,
                    new BitemporalTimestamp(now, now));
            ex.setTenantId(conf.getTenantId());
            exceptionRepository.save(ex);
            exceptionCount++;
        }

        auditLogService.record(actor, "RECONCILIATION_RUN", "RECONCILIATION", "BATCH",
                "exact=" + exactCount + ",tol=" + toleranceCount + ",1toN=" + oneToManyCount
                        + ",Nto1=" + manyToOneCount + ",scored=" + scoredCount + ",exc=" + exceptionCount,
                now);

        return new ReconciliationSummary(
                exactCount, toleranceCount, oneToManyCount, manyToOneCount, scoredCount, exceptionCount);
    }

    @Transactional
    public int escalateOverdue(Instant asOf, String escalatedOwner, String actor) {
        tenantAccessService.assertCanAccessAllTenants(actor);
        List<ReconciliationException> overdue = exceptionRepository
                .findByStatusAndSlaDeadlineBefore(ExceptionStatus.OPEN, asOf);
        for (ReconciliationException ex : overdue) {
            ex.escalate(escalatedOwner);
            exceptionRepository.save(ex);
            auditLogService.record(actor, "EXCEPTION_ESCALATED", "RECONCILIATION_EXCEPTION",
                    ex.getExceptionId(), "owner=" + escalatedOwner, asOf);
        }
        return overdue.size();
    }

    @Transactional
    public ReconciliationException decideException(String exceptionId, boolean approve, String approver, String note) {
        ReconciliationException ex = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown exception: " + exceptionId));
        tenantAccessService.assertCanAccessTenant(approver, ex.getTenantId());
        if (ex.getStatus() == ExceptionStatus.APPROVED_FIX || ex.getStatus() == ExceptionStatus.REJECTED) {
            throw new IllegalStateException("Exception already decided: " + ex.getStatus());
        }
        if (approve) {
            ex.approveFix(approver, note);
            auditLogService.record(approver, "EXCEPTION_FIX_APPROVED", "RECONCILIATION_EXCEPTION",
                    exceptionId, note, Instant.now());
        } else {
            ex.rejectFix(approver, note);
            auditLogService.record(approver, "EXCEPTION_FIX_REJECTED", "RECONCILIATION_EXCEPTION",
                    exceptionId, note, Instant.now());
        }
        return exceptionRepository.save(ex);
    }

    private void recordMatch(
            MatchLayer layer, List<Trade> trades, List<ExternalConfirmation> confs, double score, Instant now) {
        String tradeIds = trades.stream().map(Trade::getTradeId).collect(Collectors.joining(","));
        String confIds = confs.stream().map(ExternalConfirmation::getConfirmationId).collect(Collectors.joining(","));
        for (ExternalConfirmation conf : confs) {
            conf.markMatched(tradeIds);
            confirmationRepository.save(conf);
        }
        matchRepository.save(new ReconciliationMatch(
                UUID.randomUUID().toString(),
                layer,
                tradeIds,
                confIds,
                score,
                new BitemporalTimestamp(now, now)));
    }

    private static Trade findExact(ExternalConfirmation conf, List<Trade> trades) {
        return trades.stream()
                .filter(t -> sameEconomicKey(t, conf)
                        && t.getQuantity().compareTo(conf.getQuantity()) == 0
                        && t.getPrice().compareTo(conf.getPrice()) == 0)
                .findFirst()
                .orElse(null);
    }

    private static Trade findTolerance(ExternalConfirmation conf, List<Trade> trades) {
        return trades.stream()
                .filter(t -> sameEconomicKey(t, conf)
                        && t.getQuantity().compareTo(conf.getQuantity()) == 0
                        && withinPriceTolerance(t.getPrice(), conf.getPrice()))
                .findFirst()
                .orElse(null);
    }

    private static Trade findClosestSameSide(ExternalConfirmation conf, List<Trade> trades) {
        return trades.stream()
                .filter(t -> sameEconomicKey(t, conf))
                .findFirst()
                .orElse(null);
    }

    private static boolean sameEconomicKey(Trade t, ExternalConfirmation c) {
        return t.getAccountId().equals(c.getAccountId())
                && t.getInstrumentId().equals(c.getInstrumentId())
                && t.getCounterpartyId().equals(c.getCounterpartyId())
                && t.getSide() == c.getSide()
                && t.getTradeDate().equals(c.getTradeDate());
    }

    private static boolean withinPriceTolerance(BigDecimal a, BigDecimal b) {
        if (a.compareTo(BigDecimal.ZERO) == 0) {
            return false;
        }
        BigDecimal relDiff = a.subtract(b).abs().divide(a, DecimalRules.CALC_CONTEXT);
        return relDiff.compareTo(PRICE_TOLERANCE_REL) <= 0;
    }

    public record ReconciliationSummary(
            int exactMatches,
            int toleranceMatches,
            int oneToManyMatches,
            int manyToOneMatches,
            int scoredMatches,
            int exceptionsOpened) {
    }
}
