package com.finops.platform.ledger;

import com.finops.platform.workflow.ApprovalGrantedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Executes TRADE_CANCEL approvals after four-eyes maker-checker sign-off.
 */
@Component
public class TradeApprovalListener {

    private final TradeIngestionService tradeIngestionService;
    private final TradeRepository tradeRepository;

    public TradeApprovalListener(TradeIngestionService tradeIngestionService, TradeRepository tradeRepository) {
        this.tradeIngestionService = tradeIngestionService;
        this.tradeRepository = tradeRepository;
    }

    @EventListener
    public void onApprovalGranted(ApprovalGrantedEvent event) {
        if ("TRADE_CANCEL".equals(event.requestType())) {
            tradeRepository.findByTradeIdOrderByLedgerSeqAsc(event.entityId()).stream()
                    .findFirst()
                    .filter(t -> "ACTIVE".equals(t.getStatus()))
                    .ifPresent(t -> tradeIngestionService.cancelTrade(
                            event.entityId(), "Approved by " + event.checker() + ": " + event.payload(), event.checker()));
        }
    }
}
