package com.finops.platform.ledger;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.referencedata.CorporateAction;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes and posts cash dividend entitlements based on bitemporal position as of ex-date.
 */
@Service
public class DividendEntitlementService {

    private final LedgerReplayService replayService;
    private final DividendEntitlementRepository entitlementRepository;
    private final CashMovementRepository cashMovementRepository;
    private final AuditLogService auditLogService;

    public DividendEntitlementService(
            LedgerReplayService replayService,
            DividendEntitlementRepository entitlementRepository,
            CashMovementRepository cashMovementRepository,
            AuditLogService auditLogService) {
        this.replayService = replayService;
        this.entitlementRepository = entitlementRepository;
        this.cashMovementRepository = cashMovementRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public DividendEntitlement computeAndPost(String accountId, CorporateAction dividendAction, String actor) {
        if (!"DIVIDEND".equalsIgnoreCase(dividendAction.getActionType())) {
            throw new IllegalArgumentException("Expected DIVIDEND corporate action");
        }
        DecimalRules.requirePresent(dividendAction.getCashAmount(), "cashAmount");
        DecimalRules.requirePresent(dividendAction.getCurrency(), "currency");

        Instant exCutoff = dividendAction.getExDate().atStartOfDay(ZoneOffset.UTC).toInstant();
        BigDecimal posQty = replayService.replayAccountPositions(accountId, exCutoff, Instant.now()).stream()
                .filter(p -> p.instrumentId().equals(dividendAction.getInstrumentId()))
                .map(PositionView::netQuantity)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        BigDecimal cashEntitlement = DecimalRules.scaleMoney(
                posQty.multiply(dividendAction.getCashAmount(), DecimalRules.CALC_CONTEXT),
                DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "cashEntitlement");

        Instant now = Instant.now();
        BitemporalTimestamp bt = new BitemporalTimestamp(exCutoff, now);
        DividendEntitlement saved = entitlementRepository.save(new DividendEntitlement(
                UUID.randomUUID().toString(),
                dividendAction.getActionId(),
                accountId,
                dividendAction.getInstrumentId(),
                dividendAction.getExDate(),
                DecimalRules.scaleQuantity(posQty, "positionQty"),
                cashEntitlement,
                dividendAction.getCurrency(),
                bt));

        if (cashEntitlement.compareTo(BigDecimal.ZERO) != 0) {
            cashMovementRepository.save(new CashMovement(
                    UUID.randomUUID().toString(),
                    "DIV-" + dividendAction.getActionId(),
                    accountId,
                    dividendAction.getCurrency(),
                    cashEntitlement,
                    dividendAction.getExDate(),
                    bt));
        }

        auditLogService.record(actor, "DIVIDEND_ENTITLEMENT_POSTED", "DIVIDEND_ENTITLEMENT",
                saved.getEntitlementId(), cashEntitlement.toPlainString() + " " + dividendAction.getCurrency(), exCutoff);
        return saved;
    }
}
