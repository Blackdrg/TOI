package com.finops.platform.ledger;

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

    public TradeController(
            TradeIngestionService ingestionService,
            LedgerReplayService replayService,
            TradeRepository tradeRepository,
            CostBasisAndPnlService pnlService,
            FxConversionService fxService,
            AccountRepository accountRepository,
            TenantAccessService tenantAccessService) {
        this.ingestionService = ingestionService;
        this.replayService = replayService;
        this.tradeRepository = tradeRepository;
        this.pnlService = pnlService;
        this.fxService = fxService;
        this.accountRepository = accountRepository;
        this.tenantAccessService = tenantAccessService;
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
        String reason = body != null ? body.getOrDefault("reason", "Manual cancel") : "Manual cancel";
        return ingestionService.cancelTrade(tradeId, reason, principal.getName());
    }

    @PostMapping("/trades/{tradeId}/amend")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'ADMIN')")
    public Trade amendTrade(
            @PathVariable String tradeId,
            @Valid @RequestBody RecordTradeRequest request,
            Principal principal) {
        return ingestionService.amendTrade(
                tradeId,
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
                        null),
                "Amended via REST",
                principal.getName());
    }

    @GetMapping("/trades/{tradeId}")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<Trade> getTradeHistory(@PathVariable String tradeId) {
        return tradeRepository.findByTradeIdOrderByLedgerSeqAsc(tradeId);
    }

    @GetMapping("/trades/pnl")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public CostBasisAndPnlService.PnlSummary calculateFifoPnl(
            @RequestParam String accountId,
            @RequestParam String instrumentId,
            @RequestParam BigDecimal markPrice,
            Principal principal) {
        accountRepository.findById(accountId).ifPresent(acc ->
                tenantAccessService.assertCanAccessTenant(principal.getName(), acc.getTenantId()));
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
            @RequestParam LocalDate asOfDate) {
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
        if (accountId != null && !accountId.isBlank()) {
            accountRepository.findById(accountId).ifPresent(acc ->
                    tenantAccessService.assertCanAccessTenant(principal.getName(), acc.getTenantId()));
            return replayService.replayAccountPositions(accountId, asOfEventTime, asOfRecordedTime);
        }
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
