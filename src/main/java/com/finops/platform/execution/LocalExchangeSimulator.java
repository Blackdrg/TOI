package com.finops.platform.execution;

import com.finops.platform.ledger.Side;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;
import quickfix.field.AvgPx;
import quickfix.field.ClOrdID;
import quickfix.field.CumQty;
import quickfix.field.ExecID;
import quickfix.field.ExecType;
import quickfix.field.LeavesQty;
import quickfix.field.OrdStatus;
import quickfix.field.OrderID;
import quickfix.fix44.ExecutionReport;

/**
 * Local exchange simulator and FIX sequence-gap recovery tracker for safe offline execution testing.
 */
@Component
public class LocalExchangeSimulator {

    private final OrderExecutionService executionService;
    private final ExecutionOrderRepository orderRepository;
    private final AtomicInteger expectedInboundSeq = new AtomicInteger(1);
    private final Map<Integer, ExecutionReport> sentReportsBySeq = new ConcurrentHashMap<>();
    private final AtomicInteger outboundSeq = new AtomicInteger(1);

    public LocalExchangeSimulator(
            OrderExecutionService executionService,
            ExecutionOrderRepository orderRepository) {
        this.executionService = executionService;
        this.orderRepository = orderRepository;
    }

    public ExecutionReport simulateFill(
            String orderId, String venue, BigDecimal fillQty, BigDecimal fillPrice, String actor) {
        ExecutionFill fill = executionService.recordFill(orderId, venue, fillQty, fillPrice, actor);
        ExecutionOrder order = orderRepository.findById(orderId).orElseThrow();
        int seq = outboundSeq.getAndIncrement();

        char fixSide = order.getSide() == Side.BUY ? quickfix.field.Side.BUY : quickfix.field.Side.SELL;
        char ordStatus = order.getState() == OrderState.FILLED ? OrdStatus.FILLED : OrdStatus.PARTIALLY_FILLED;
        double leaves = Math.max(0.0, order.getQuantity().subtract(order.getFilledQuantity()).doubleValue());

        ExecutionReport report = new ExecutionReport(
                new OrderID(orderId),
                new ExecID(fill.getFillId()),
                new ExecType(ExecType.TRADE),
                new OrdStatus(ordStatus),
                new quickfix.field.Side(fixSide),
                new LeavesQty(leaves),
                new CumQty(order.getFilledQuantity().doubleValue()),
                new AvgPx(order.getAvgFillPrice().doubleValue()));
        report.set(new ClOrdID(order.getClientOrderId()));
        sentReportsBySeq.put(seq, report);
        return report;
    }

    public boolean processInboundSequence(int seqNum) {
        int expected = expectedInboundSeq.get();
        if (seqNum < expected) {
            return false; // Duplicate/stale sequence
        }
        if (seqNum > expected) {
            throw new SequenceGapException(expected, seqNum - 1);
        }
        expectedInboundSeq.incrementAndGet();
        return true;
    }

    public java.util.List<ExecutionReport> recoverResend(int fromSeq, int toSeq) {
        java.util.List<ExecutionReport> recovered = new java.util.ArrayList<>();
        for (int s = fromSeq; s <= toSeq; s++) {
            ExecutionReport r = sentReportsBySeq.get(s);
            if (r != null) {
                recovered.add(r);
            }
        }
        return recovered;
    }

    public static final class SequenceGapException extends RuntimeException {
        private final int fromSeq;
        private final int toSeq;

        public SequenceGapException(int fromSeq, int toSeq) {
            super("FIX sequence gap detected: " + fromSeq + ".." + toSeq);
            this.fromSeq = fromSeq;
            this.toSeq = toSeq;
        }

        public int getFromSeq() {
            return fromSeq;
        }

        public int getToSeq() {
            return toSeq;
        }
    }
}
