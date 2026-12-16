package com.finops.platform.ledger;

import com.finops.platform.common.DecimalRules;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Replays append-only trade records up to any (eventTime, recordedTime) pair to reproduce historical positions.
 */
@Service
public class LedgerReplayService {

    private final TradeRepository tradeRepository;

    public LedgerReplayService(TradeRepository tradeRepository) {
        this.tradeRepository = tradeRepository;
    }

    @Transactional(readOnly = true)
    public List<PositionView> replayPositions(Instant asOfEventTime, Instant asOfRecordedTime) {
        DecimalRules.requirePresent(asOfEventTime, "asOfEventTime");
        DecimalRules.requirePresent(asOfRecordedTime, "asOfRecordedTime");
        List<Trade> trades = tradeRepository.findForBitemporalReplay(asOfEventTime, asOfRecordedTime);
        return aggregate(trades, asOfEventTime, asOfRecordedTime);
    }

    @Transactional(readOnly = true)
    public List<PositionView> replayAccountPositions(String accountId, Instant asOfEventTime, Instant asOfRecordedTime) {
        DecimalRules.requirePresent(accountId, "accountId");
        DecimalRules.requirePresent(asOfEventTime, "asOfEventTime");
        DecimalRules.requirePresent(asOfRecordedTime, "asOfRecordedTime");
        List<Trade> trades = tradeRepository.findForAccountBitemporalReplay(accountId, asOfEventTime, asOfRecordedTime);
        return aggregate(trades, asOfEventTime, asOfRecordedTime);
    }

    public static List<PositionView> aggregate(List<Trade> trades, Instant asOfEventTime, Instant asOfRecordedTime) {
        Map<PositionKey, Accumulator> byKey = new LinkedHashMap<>();
        for (Trade trade : trades) {
            PositionKey key = new PositionKey(trade.getAccountId(), trade.getInstrumentId(), trade.getCurrency());
            byKey.computeIfAbsent(key, ignored -> new Accumulator()).apply(trade);
        }
        return byKey.entrySet().stream()
                .map(entry -> {
                    PositionKey k = entry.getKey();
                    Accumulator a = entry.getValue();
                    return new PositionView(
                            k.accountId(),
                            k.instrumentId(),
                            k.currency(),
                            a.netQuantity,
                            a.grossBuyQuantity,
                            a.grossSellQuantity,
                            a.netCashImpact,
                            a.tradeCount,
                            asOfEventTime,
                            asOfRecordedTime);
                })
                .toList();
    }

    private record PositionKey(String accountId, String instrumentId, String currency) {
    }

    private static final class Accumulator {
        private BigDecimal netQuantity = BigDecimal.ZERO.setScale(DecimalRules.QUANTITY_SCALE, DecimalRules.DEFAULT_ROUNDING);
        private BigDecimal grossBuyQuantity = BigDecimal.ZERO.setScale(DecimalRules.QUANTITY_SCALE, DecimalRules.DEFAULT_ROUNDING);
        private BigDecimal grossSellQuantity = BigDecimal.ZERO.setScale(DecimalRules.QUANTITY_SCALE, DecimalRules.DEFAULT_ROUNDING);
        private BigDecimal netCashImpact = BigDecimal.ZERO.setScale(DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING);
        private int tradeCount = 0;

        void apply(Trade trade) {
            if (trade.getSide() == Side.BUY) {
                netQuantity = netQuantity.add(trade.getQuantity());
                grossBuyQuantity = grossBuyQuantity.add(trade.getQuantity());
                netCashImpact = netCashImpact.subtract(trade.getNotional());
            } else {
                netQuantity = netQuantity.subtract(trade.getQuantity());
                grossSellQuantity = grossSellQuantity.add(trade.getQuantity());
                netCashImpact = netCashImpact.add(trade.getNotional());
            }
            tradeCount++;
        }
    }
}
