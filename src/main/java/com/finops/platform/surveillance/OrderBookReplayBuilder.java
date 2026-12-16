package com.finops.platform.surveillance;

import com.finops.platform.ledger.Side;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Reconstructs time-ordered order-book state transitions (NEW, MODIFY, CANCEL, FILL) for case evidence.
 */
@Component
public class OrderBookReplayBuilder {

    public List<BookReplayStep> replay(List<SurveillanceDetector.OrderEvent> events) {
        List<SurveillanceDetector.OrderEvent> sorted = events.stream()
                .sorted(Comparator.comparing(SurveillanceDetector.OrderEvent::eventTime))
                .toList();

        Map<String, ActiveOrder> activeBook = new LinkedHashMap<>();
        List<BookReplayStep> steps = new ArrayList<>(sorted.size());

        for (var e : sorted) {
            switch (e.eventType().toUpperCase()) {
                case "NEW" -> activeBook.put(e.orderId(), new ActiveOrder(e.orderId(), e.side(), e.quantity(), e.price()));
                case "MODIFY" -> activeBook.put(e.orderId(), new ActiveOrder(e.orderId(), e.side(), e.quantity(), e.price()));
                case "CANCEL" -> activeBook.remove(e.orderId());
                case "FILL" -> {
                    ActiveOrder existing = activeBook.get(e.orderId());
                    if (existing != null) {
                        BigDecimal rem = existing.remainingQty.subtract(e.quantity());
                        if (rem.compareTo(BigDecimal.ZERO) <= 0) {
                            activeBook.remove(e.orderId());
                        } else {
                            activeBook.put(e.orderId(), new ActiveOrder(e.orderId(), existing.side, rem, existing.price));
                        }
                    }
                }
                default -> {
                }
            }
            BigDecimal totalBidQty = activeBook.values().stream()
                    .filter(o -> o.side == Side.BUY)
                    .map(o -> o.remainingQty)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalAskQty = activeBook.values().stream()
                    .filter(o -> o.side == Side.SELL)
                    .map(o -> o.remainingQty)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            steps.add(new BookReplayStep(
                    e.eventTime(),
                    e.orderId(),
                    e.eventType(),
                    e.side(),
                    e.quantity(),
                    e.price(),
                    activeBook.size(),
                    totalBidQty,
                    totalAskQty));
        }
        return steps;
    }

    private record ActiveOrder(String orderId, Side side, BigDecimal remainingQty, BigDecimal price) {
    }

    public record BookReplayStep(
            Instant eventTime,
            String orderId,
            String eventType,
            Side side,
            BigDecimal quantity,
            BigDecimal price,
            int openOrdersInBook,
            BigDecimal restingBidQty,
            BigDecimal restingAskQty) {
    }
}
