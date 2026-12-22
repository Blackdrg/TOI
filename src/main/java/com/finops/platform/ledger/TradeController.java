package com.finops.platform.ledger;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.security.TenantAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class TradeController {

    private final TradeIngestionService ingestionService;
    private final LedgerReplayService replayService;
    private final TradeRepository tradeRepository;
    private final CostBasisAndPnlService pnlService;
    private final FxConversionService fxService;
    private final AccountRepository accountRepository;
    private final TenantAccessService tenantAccessService;
    private final AuditLogService auditLogService;

    public TradeController(
            TradeIngestionService ingestionService,
            LedgerReplayService replayService,
            TradeRepository tradeRepository,
            CostBasisAndPnlService pnlService,
            FxConversionService fxService,
            AccountRepository accountRepository,
            TenantAccessService tenantAccessService,
            AuditLogService auditLogService) {
        this.ingestionService = ingestionService;
        this.replayService = replayService;
        this.tradeRepository = tradeRepository;
        this.pnlService = pnlService;
        this.fxService = fxService;
        this.accountRepository = accountRepository;
        this.tenantAccessService = tenantAccessService;
        this.auditLogService = auditLogService;
    }

    @PostMapping("/trades")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'ADMIN')")
    public Trade recordTrade(@Valid @RequestBody RecordTradeRequest request, Principal principal) {
        String actor = principal != null ? principal.getName() : "system";
        return ingestionService.recordTrade(
                new TradeIngestionService.RecordTradeCommand(
                        request.tradeId(),
                        request.accountId(),
                        request.instrumentId(),
                        request.counterpartyId(),
                        request.side(),
                        request.quantity(),
                        request.price(),
                        request.eventTime(),
                        request.sourceSystem(),
                        request.reversalOfTradeId()),
                request.idempotencyKey(),
                null,
                actor);
    }

    @PostMapping("/trades/{tradeId}/cancel")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'ADMIN')")
    public Trade cancelTrade(
            @PathVariable String tradeId,
            @RequestBody(required = false) Map<String, String> body,
            Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        throw new org.springframework.security.access.AccessDeniedException(
                "Direct trade cancel is blocked; submit a TRADE_CANCEL request via /api/v1/approvals");
    }

    @PostMapping("/trades/{tradeId}/amend")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'ADMIN')")
    public Trade amendTrade(
            @PathVariable String tradeId,
            @Valid @RequestBody RecordTradeRequest request,
            Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        throw new org.springframework.security.access.AccessDeniedException(
                "Direct trade amend is blocked; submit a TRADE_AMEND request via /api/v1/approvals");
    }

    @GetMapping("/trades/{tradeId}")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<Trade> getTradeHistory(@PathVariable String tradeId, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        List<Trade> history = tradeRepository.findByTradeIdOrderByLedgerSeqAsc(tradeId);
        if (!history.isEmpty()) {
            tenantAccessService.assertCanAccessAccount(actor, history.getFirst().getAccountId());
        }
        return history;
    }

    @GetMapping("/trades/pnl")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public CostBasisAndPnlService.PnlSummary calculateFifoPnl(
            @RequestParam String accountId,
            @RequestParam String instrumentId,
            @RequestParam BigDecimal markPrice,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.assertCanAccessAccount(actor, accountId);
        List<Trade> trades = tradeRepository.findForAccountBitemporalReplay(accountId, Instant.now(), Instant.now())
                .stream()
                .filter(t -> t.getInstrumentId().equals(instrumentId))
                .toList();
        return pnlService.calculateFifo(trades, markPrice);
    }

    @GetMapping("/fx/convert")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public Map<String, Object> convertFx(
            @RequestParam BigDecimal amount,
            @RequestParam String fromCurrency,
            @RequestParam String toCurrency,
            @RequestParam LocalDate asOfDate,
            Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        BigDecimal converted = fxService.convert(amount, fromCurrency, toCurrency, asOfDate, 4);
        return Map.of("amount", amount, "from", fromCurrency, "to", toCurrency, "converted", converted);
    }

    @GetMapping("/positions/replay")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<PositionView> replayPositions(
            @RequestParam Instant asOfEventTime,
            @RequestParam Instant asOfRecordedTime,
            @RequestParam(required = false) String accountId,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        if (accountId != null && !accountId.isBlank()) {
            tenantAccessService.assertCanAccessAccount(actor, accountId);
            auditLogService.record(actor, "POSITION_REPLAY_READ", "ACCOUNT", accountId, "asOf=" + asOfEventTime, Instant.now());
            return replayService.replayAccountPositions(accountId, asOfEventTime, asOfRecordedTime);
        }
        tenantAccessService.assertCanAccessAllTenants(actor);
        auditLogService.record(actor, "POSITION_REPLAY_READ", "ACCOUNT", "ALL", "asOf=" + asOfEventTime, Instant.now());
        return replayService.replayPositions(asOfEventTime, asOfRecordedTime);
    }

    public record RecordTradeRequest(
            @NotBlank String tradeId,
            @NotBlank String accountId,
            @NotBlank String instrumentId,
            @NotBlank String counterpartyId,
            @NotNull Side side,
            @NotNull BigDecimal quantity,
            @NotNull BigDecimal price,
            @NotNull Instant eventTime,
            @NotBlank String sourceSystem,
            String reversalOfTradeId,
            String idempotencyKey) {
    }
}
