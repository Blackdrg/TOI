package com.finops.platform.ledger;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.connectors.OutboxService;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import com.finops.platform.referencedata.ReferenceConfigProperties;
import com.finops.platform.referencedata.SettlementDateCalculator;
import com.finops.platform.security.TenantAccessService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ingests trades into the append-only ledger with full bitemporal timestamps,
 * deterministic BigDecimal calculations, and tamper-evident audit logging.
 */
@Service
public class TradeIngestionService {

    public static final String FORMULA_VERSION = "CASH_EQUITY_V1";

    private final TradeRepository tradeRepository;
    private final CashMovementRepository cashMovementRepository;
    private final InstrumentRepository instrumentRepository;
    private final AccountRepository accountRepository;
    private final CounterpartyRepository counterpartyRepository;
    private final ReferenceConfigProperties referenceConfig;
    private final SettlementDateCalculator settlementDateCalculator;
    private final AuditLogService auditLogService;
    private final OutboxService outboxService;
    private final TenantAccessService tenantAccessService;

    public TradeIngestionService(
            TradeRepository tradeRepository,
            CashMovementRepository cashMovementRepository,
            InstrumentRepository instrumentRepository,
            AccountRepository accountRepository,
            CounterpartyRepository counterpartyRepository,
            ReferenceConfigProperties referenceConfig,
            SettlementDateCalculator settlementDateCalculator,
            AuditLogService auditLogService,
            OutboxService outboxService,
            TenantAccessService tenantAccessService) {
        this.tradeRepository = tradeRepository;
        this.cashMovementRepository = cashMovementRepository;
        this.instrumentRepository = instrumentRepository;
        this.accountRepository = accountRepository;
        this.counterpartyRepository = counterpartyRepository;
        this.referenceConfig = referenceConfig;
        this.settlementDateCalculator = settlementDateCalculator;
        this.auditLogService = auditLogService;
        this.outboxService = outboxService;
        this.tenantAccessService = tenantAccessService;
    }

    @Transactional
    public Trade recordTrade(RecordTradeCommand command, String actor) {
        return recordTrade(command, null, null, actor);
    }

    @Transactional
    public Trade recordTrade(RecordTradeCommand command, String idempotencyKey, String amendedFromTradeId, String actor) {
        DecimalRules.requirePresent(command, "command");
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = tradeRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        DecimalRules.requirePresent(command.tradeId(), "tradeId");
        DecimalRules.requirePresent(command.accountId(), "accountId");
        DecimalRules.requirePresent(command.instrumentId(), "instrumentId");
        DecimalRules.requirePresent(command.counterpartyId(), "counterpartyId");
        DecimalRules.requirePresent(command.side(), "side");
        DecimalRules.requirePresent(command.eventTime(), "eventTime");
        DecimalRules.requirePresent(command.sourceSystem(), "sourceSystem");

        BigDecimal qty = DecimalRules.scaleQuantity(DecimalRules.requirePositive(command.quantity(), "quantity"), "quantity");
        BigDecimal price = DecimalRules.scalePrice(DecimalRules.requirePositive(command.price(), "price"), "price");

        Instrument instrument = instrumentRepository.findById(command.instrumentId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown instrument: " + command.instrumentId()));
        var account = accountRepository.findById(command.accountId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown account: " + command.accountId()));
        tenantAccessService.assertCanAccessTenant(actor, account.getTenantId());
        counterpartyRepository.findById(command.counterpartyId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown counterparty: " + command.counterpartyId()));

        var currencySpec = referenceConfig.requireCurrency(instrument.getCurrency());
        BigDecimal notional = DecimalRules.computeNotional(
                qty, price, currencySpec.getDecimalPlaces(), currencySpec.getRoundingMode());

        LocalDate tradeDate = settlementDateCalculator.tradeDateFor(command.eventTime(), instrument.getSettlementCycleId());
        LocalDate settlementDate = settlementDateCalculator.calculateSettlementDate(tradeDate, instrument.getSettlementCycleId());

        Instant recordedTime = Instant.now();
        BitemporalTimestamp bitemporal = new BitemporalTimestamp(command.eventTime(), recordedTime);

        Trade trade = new Trade(
                command.tradeId(),
                command.accountId(),
                command.instrumentId(),
                command.counterpartyId(),
                command.side(),
                qty,
                price,
                notional,
                instrument.getCurrency(),
                tradeDate,
                settlementDate,
                command.sourceSystem(),
                FORMULA_VERSION,
                command.reversalOfTradeId(),
                bitemporal);
        trade.setIdempotencyKey(idempotencyKey);
        trade.setAmendedFromTradeId(amendedFromTradeId);
        Trade saved = tradeRepository.save(trade);

        BigDecimal cashAmount = command.side() == Side.BUY ? notional.negate() : notional;
        CashMovement movement = new CashMovement(
                UUID.randomUUID().toString(),
                saved.getTradeId(),
                saved.getAccountId(),
                saved.getCurrency(),
                DecimalRules.scaleMoney(cashAmount, DecimalRules.DEFAULT_MONEY_SCALE, currencySpec.getRoundingMode(), "cashAmount"),
                settlementDate,
                bitemporal);
        cashMovementRepository.save(movement);

        String canonicalPayload = String.join("|",
                saved.getTradeId(),
                saved.getAccountId(),
                saved.getInstrumentId(),
                saved.getSide().name(),
                saved.getQuantity().toPlainString(),
                saved.getPrice().toPlainString(),
                saved.getNotional().toPlainString(),
                saved.getCurrency(),
                saved.getSettlementDate().toString(),
                saved.getFormulaVersion());

        auditLogService.record(actor, "TRADE_RECORDED", "TRADE", saved.getTradeId(), canonicalPayload, command.eventTime());
        outboxService.enqueue("finops.trades", saved.getTradeId(), canonicalPayload);
        return saved;
    }

    @Transactional
    Trade cancelTrade(String originalTradeId, String reason, String actor) {
        List<Trade> history = tradeRepository.findByTradeIdOrderByLedgerSeqAsc(originalTradeId);
        if (history.isEmpty()) {
            throw new IllegalArgumentException("Unknown tradeId: " + originalTradeId);
        }
        Trade original = history.getFirst();
        tenantAccessService.assertCanAccessAccount(actor, original.getAccountId());
        if (!"ACTIVE".equals(original.getStatus())) {
            throw new IllegalStateException("Trade is not ACTIVE: " + original.getStatus());
        }
        original.setStatus("CANCELLED");
        tradeRepository.save(original);

        Side reversalSide = original.getSide() == Side.BUY ? Side.SELL : Side.BUY;
        Trade reversal = recordTrade(
                new RecordTradeCommand(
                        original.getTradeId() + "-REV-" + UUID.randomUUID().toString().substring(0, 8),
                        original.getAccountId(),
                        original.getInstrumentId(),
                        original.getCounterpartyId(),
                        reversalSide,
                        original.getQuantity(),
                        original.getPrice(),
                        original.getTimestamp().getEventTime(),
                        "LEDGER_CANCEL",
                        originalTradeId),
                null, null, actor);
        auditLogService.record(actor, "TRADE_CANCELLED", "TRADE", originalTradeId, reason, Instant.now());
        return reversal;
    }

    @Transactional
    Trade amendTrade(String originalTradeId, RecordTradeCommand amendedCommand, String reason, String actor) {
        List<Trade> history = tradeRepository.findByTradeIdOrderByLedgerSeqAsc(originalTradeId);
        if (history.isEmpty()) {
            throw new IllegalArgumentException("Unknown tradeId: " + originalTradeId);
        }
        Trade original = history.getFirst();
        tenantAccessService.assertCanAccessAccount(actor, original.getAccountId());
        if (!"ACTIVE".equals(original.getStatus())) {
            throw new IllegalStateException("Trade is not ACTIVE: " + original.getStatus());
        }
        original.setStatus("AMENDED");
        tradeRepository.save(original);

        Side reversalSide = original.getSide() == Side.BUY ? Side.SELL : Side.BUY;
        recordTrade(
                new RecordTradeCommand(
                        original.getTradeId() + "-AMD-REV-" + UUID.randomUUID().toString().substring(0, 8),
                        original.getAccountId(),
                        original.getInstrumentId(),
                        original.getCounterpartyId(),
                        reversalSide,
                        original.getQuantity(),
                        original.getPrice(),
                        original.getTimestamp().getEventTime(),
                        "LEDGER_AMEND_REVERSAL",
                        originalTradeId),
                null, null, actor);

        Trade amended = recordTrade(amendedCommand, null, originalTradeId, actor);
        auditLogService.record(actor, "TRADE_AMENDED", "TRADE", originalTradeId,
                "newTradeId=" + amended.getTradeId() + "|reason=" + reason, Instant.now());
        return amended;
    }

    public record RecordTradeCommand(
            String tradeId,
            String accountId,
            String instrumentId,
            String counterpartyId,
            Side side,
            BigDecimal quantity,
            BigDecimal price,
            Instant eventTime,
            String sourceSystem,
            String reversalOfTradeId) {
    }
}
