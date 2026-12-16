package com.finops.platform.reconciliation;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.ledger.CashMovement;
import com.finops.platform.ledger.CashMovementRepository;
import com.finops.platform.ledger.LedgerReplayService;
import com.finops.platform.ledger.PositionView;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reconciles internal bitemporal positions and cash movements against external custodian statements.
 */
@Service
public class CashAndPositionReconciliationService {

    private final LedgerReplayService replayService;
    private final CashMovementRepository cashMovementRepository;
    private final ReconciliationExceptionRepository exceptionRepository;
    private final AuditLogService auditLogService;

    public CashAndPositionReconciliationService(
            LedgerReplayService replayService,
            CashMovementRepository cashMovementRepository,
            ReconciliationExceptionRepository exceptionRepository,
            AuditLogService auditLogService) {
        this.replayService = replayService;
        this.cashMovementRepository = cashMovementRepository;
        this.exceptionRepository = exceptionRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public StatementReconResult reconcilePositions(
            String accountId, Instant asOf, List<ExternalPositionLine> externalPositions, String actor) {
        Map<String, BigDecimal> internalByInst = replayService.replayAccountPositions(accountId, asOf, asOf).stream()
                .collect(Collectors.toMap(PositionView::instrumentId, PositionView::netQuantity));

        int matched = 0;
        List<ReconciliationException> breaks = new ArrayList<>();
        Instant now = Instant.now();

        for (ExternalPositionLine ext : externalPositions) {
            BigDecimal internalQty = internalByInst.getOrDefault(ext.instrumentId(), BigDecimal.ZERO);
            if (internalQty.compareTo(ext.quantity()) == 0) {
                matched++;
            } else {
                breaks.add(exceptionRepository.save(new ReconciliationException(
                        UUID.randomUUID().toString(),
                        BreakType.QUANTITY,
                        accountId + ":" + ext.instrumentId(),
                        ext.statementRef(),
                        "ops_maker",
                        now.plus(Duration.ofHours(4)),
                        0.50,
                        "Position break: internal=" + internalQty + " vs custodian=" + ext.quantity(),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        ext.currency(),
                        "Investigate custodian position diff for " + ext.instrumentId(),
                        new BitemporalTimestamp(now, now))));
            }
        }
        auditLogService.record(actor, "POSITION_RECON_RUN", "ACCOUNT", accountId,
                "matched=" + matched + "|breaks=" + breaks.size(), now);
        return new StatementReconResult(matched, breaks.size(), breaks);
    }

    @Transactional
    public StatementReconResult reconcileCash(
            String accountId, LocalDate valueDate, List<ExternalCashLine> externalCash, String actor) {
        Map<String, BigDecimal> internalByCcy = cashMovementRepository.findAll().stream()
                .filter(c -> c.getAccountId().equals(accountId) && c.getValueDate().equals(valueDate))
                .collect(Collectors.groupingBy(
                        CashMovement::getCurrency,
                        Collectors.reducing(BigDecimal.ZERO, CashMovement::getAmount, BigDecimal::add)));

        int matched = 0;
        List<ReconciliationException> breaks = new ArrayList<>();
        Instant now = Instant.now();

        for (ExternalCashLine ext : externalCash) {
            BigDecimal internalAmt = internalByCcy.getOrDefault(ext.currency(), BigDecimal.ZERO);
            if (internalAmt.compareTo(ext.netCashAmount()) == 0) {
                matched++;
            } else {
                breaks.add(exceptionRepository.save(new ReconciliationException(
                        UUID.randomUUID().toString(),
                        BreakType.SETTLEMENT_INSTRUCTION,
                        accountId + ":" + ext.currency(),
                        ext.statementRef(),
                        "ops_maker",
                        now.plus(Duration.ofHours(4)),
                        0.60,
                        "Cash break: internal=" + internalAmt + " vs custodian=" + ext.netCashAmount(),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        ext.currency(),
                        "Investigate cash settlement break on " + valueDate,
                        new BitemporalTimestamp(now, now))));
            }
        }
        auditLogService.record(actor, "CASH_RECON_RUN", "ACCOUNT", accountId,
                "matched=" + matched + "|breaks=" + breaks.size(), now);
        return new StatementReconResult(matched, breaks.size(), breaks);
    }

    public record ExternalPositionLine(String statementRef, String instrumentId, BigDecimal quantity, String currency) {
    }

    public record ExternalCashLine(String statementRef, String currency, BigDecimal netCashAmount) {
    }

    public record StatementReconResult(int matchedCount, int breakCount, List<ReconciliationException> breaks) {
    }
}
