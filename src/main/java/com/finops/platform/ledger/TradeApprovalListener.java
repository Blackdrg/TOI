package com.finops.platform.ledger;

import com.finops.platform.workflow.ApprovalGrantedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Executes TRADE_CANCEL and TRADE_AMEND approvals after four-eyes maker-checker sign-off.
 */
@Component
public class TradeApprovalListener {

    private final TradeIngestionService tradeIngestionService;
    private final TradeRepository tradeRepository;
    private final ObjectMapper objectMapper;

    public TradeApprovalListener(
            TradeIngestionService tradeIngestionService,
            TradeRepository tradeRepository,
            ObjectMapper objectMapper) {
        this.tradeIngestionService = tradeIngestionService;
        this.tradeRepository = tradeRepository;
        this.objectMapper = objectMapper;
    }

    @EventListener
    public void onApprovalGranted(ApprovalGrantedEvent event) {
        if ("TRADE_CANCEL".equals(event.requestType())) {
            tradeRepository.findByTradeIdOrderByLedgerSeqAsc(event.entityId()).stream()
                    .findFirst()
                    .filter(t -> "ACTIVE".equals(t.getStatus()))
                    .ifPresent(t -> tradeIngestionService.cancelTrade(
                            event.entityId(), "Approved by " + event.checker() + ": " + event.payload(), event.checker()));
        } else if ("TRADE_AMEND".equals(event.requestType())) {
            tradeRepository.findByTradeIdOrderByLedgerSeqAsc(event.entityId()).stream()
                    .findFirst()
                    .filter(t -> "ACTIVE".equals(t.getStatus()))
                    .ifPresent(t -> {
                        TradeIngestionService.RecordTradeCommand cmd = objectMapper.readValue(
                                event.payload(), TradeIngestionService.RecordTradeCommand.class);
                        tradeIngestionService.amendTrade(
                                event.entityId(), cmd, "Approved by " + event.checker(), event.checker());
                    });
        }
    }
}
