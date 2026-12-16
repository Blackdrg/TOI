package com.finops.platform.ledger;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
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

    public TradeController(
            TradeIngestionService ingestionService,
            LedgerReplayService replayService,
            TradeRepository tradeRepository) {
        this.ingestionService = ingestionService;
        this.replayService = replayService;
        this.tradeRepository = tradeRepository;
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
                actor);
    }

    @GetMapping("/trades/{tradeId}")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<Trade> getTradeHistory(@PathVariable String tradeId) {
        return tradeRepository.findByTradeIdOrderByLedgerSeqAsc(tradeId);
    }

    @GetMapping("/positions/replay")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<PositionView> replayPositions(
            @RequestParam Instant asOfEventTime,
            @RequestParam Instant asOfRecordedTime,
            @RequestParam(required = false) String accountId) {
        if (accountId != null && !accountId.isBlank()) {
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
            String reversalOfTradeId) {
    }
}
