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
    private final AtomicInteger expectedInboundSeq = new AtomicInteger(1);
    private final Map<Integer, ExecutionReport> sentReportsBySeq = new ConcurrentHashMap<>();
    private final AtomicInteger outboundSeq = new AtomicInteger(1);

    public LocalExchangeSimulator(OrderExecutionService executionService) {
        this.executionService = executionService;
    }

    public ExecutionReport simulateFill(
            String orderId, String venue, BigDecimal fillQty, BigDecimal fillPrice, String actor) {
        ExecutionFill fill = executionService.recordFill(orderId, venue, fillQty, fillPrice, actor);
        int seq = outboundSeq.getAndIncrement();

        ExecutionReport report = new ExecutionReport(
                new OrderID(orderId),
                new ExecID(fill.getFillId()),
                new ExecType(ExecType.TRADE),
                new OrdStatus(OrdStatus.PARTIALLY_FILLED),
                new quickfix.field.Side(quickfix.field.Side.BUY),
                new LeavesQty(0.0),
                new CumQty(fillQty.doubleValue()),
                new AvgPx(fillPrice.doubleValue()));
        report.set(new ClOrdID(orderId));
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
