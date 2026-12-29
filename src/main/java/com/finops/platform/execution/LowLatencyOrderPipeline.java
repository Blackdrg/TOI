package com.finops.platform.execution;

import com.lmax.disruptor.InsufficientCapacityException;
import com.lmax.disruptor.RingBuffer;
import com.lmax.disruptor.YieldingWaitStrategy;
import com.lmax.disruptor.dsl.Disruptor;
import com.lmax.disruptor.dsl.ProducerType;
import com.lmax.disruptor.util.DaemonThreadFactory;
import jakarta.annotation.PreDestroy;
import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Low-latency, low-GC order handling path backed by an LMAX Disruptor ring buffer.
 * Enforces pre-trade controls before publishing and uses non-blocking tryNext() to prevent silent overflow.
 */
@Component
public class LowLatencyOrderPipeline {

    public static final int DEFAULT_RING_BUFFER_SIZE = 1024;
    private static final long MAX_QTY_FIXED = 100_000L * 10_000L;

    private final Disruptor<OrderSlot> disruptor;
    private final RingBuffer<OrderSlot> ringBuffer;
    private final KillSwitchService killSwitchService;
    private final PreTradeControlService preTradeControlService;
    private final AtomicLong processedCount = new AtomicLong(0);
    private final AtomicLong rejectedCount = new AtomicLong(0);

    public LowLatencyOrderPipeline(KillSwitchService killSwitchService) {
        this(killSwitchService, null, DEFAULT_RING_BUFFER_SIZE);
    }

    @Autowired
    public LowLatencyOrderPipeline(
            KillSwitchService killSwitchService,
            PreTradeControlService preTradeControlService) {
        this(killSwitchService, preTradeControlService, DEFAULT_RING_BUFFER_SIZE);
    }

    public LowLatencyOrderPipeline(
            KillSwitchService killSwitchService,
            PreTradeControlService preTradeControlService,
            int ringBufferSize) {
        this.killSwitchService = killSwitchService;
        this.preTradeControlService = preTradeControlService;
        this.disruptor = new Disruptor<>(
                OrderSlot::new,
                ringBufferSize,
                DaemonThreadFactory.INSTANCE,
                ProducerType.MULTI,
                new YieldingWaitStrategy());

        this.disruptor.handleEventsWith((slot, sequence, endOfBatch) -> {
            if (!killSwitchService.isOrderSubmissionAllowed()
                    || slot.quantityFixed <= 0
                    || slot.quantityFixed > MAX_QTY_FIXED
                    || slot.priceFixed <= 0) {
                rejectedCount.incrementAndGet();
            } else {
                processedCount.incrementAndGet();
            }
        });
        this.ringBuffer = this.disruptor.start();
    }

    /**
     * Full pre-trade-checked publish with non-blocking ring-buffer capacity enforcement.
     */
    public PublishResult tryPublishChecked(
            String clientOrderId,
            BigDecimal quantity,
            BigDecimal limitPrice,
            BigDecimal referencePrice,
            BigDecimal currentPositionQty) {
        return tryPublishChecked(null, clientOrderId, quantity, limitPrice, referencePrice, currentPositionQty);
    }

    public PublishResult tryPublishChecked(
            String tenantId,
            String clientOrderId,
            BigDecimal quantity,
            BigDecimal limitPrice,
            BigDecimal referencePrice,
            BigDecimal currentPositionQty) {
        if (tenantId != null && !tenantId.isBlank() && !killSwitchService.isOrderSubmissionAllowed(tenantId)) {
            rejectedCount.incrementAndGet();
            return new PublishResult(false, -1L, "Tenant kill switch or safety gate active for tenant " + tenantId);
        }
        if (preTradeControlService != null) {
            var check = preTradeControlService.validate(
                    clientOrderId, quantity, limitPrice, referencePrice, currentPositionQty);
            if (!check.passed()) {
                rejectedCount.incrementAndGet();
                return new PublishResult(false, -1L, check.reason());
            }
        }
        long qtyFixed = quantity.multiply(BigDecimal.valueOf(10_000)).longValue();
        long pxFixed = limitPrice.multiply(BigDecimal.valueOf(10_000)).longValue();
        return tryPublishRaw(orderIdHash(clientOrderId), qtyFixed, pxFixed);
    }

    private static long orderIdHash(String clientOrderId) {
        return clientOrderId != null ? clientOrderId.hashCode() : 0L;
    }

    public long publish(long orderIdHash, long quantityFixed, long priceFixed) {
        var res = tryPublishRaw(orderIdHash, quantityFixed, priceFixed);
        if (!res.accepted()) {
            throw new IllegalStateException("Disruptor rejected order: " + res.reason());
        }
        return res.sequence();
    }

    public PublishResult tryPublishRaw(long orderIdHash, long quantityFixed, long priceFixed) {
        if (!killSwitchService.isOrderSubmissionAllowed()) {
            rejectedCount.incrementAndGet();
            return new PublishResult(false, -1L, "SAFE_MODE_OR_KILL_SWITCH_ACTIVE");
        }
        if (quantityFixed <= 0 || quantityFixed > MAX_QTY_FIXED || priceFixed <= 0) {
            rejectedCount.incrementAndGet();
            return new PublishResult(false, -1L, "PRE_TRADE_LIMIT_VIOLATION");
        }
        final long seq;
        try {
            seq = ringBuffer.tryNext();
        } catch (InsufficientCapacityException e) {
            rejectedCount.incrementAndGet();
            return new PublishResult(false, -1L, "RING_BUFFER_FULL");
        }
        try {
            OrderSlot slot = ringBuffer.get(seq);
            slot.orderIdHash = orderIdHash;
            slot.quantityFixed = quantityFixed;
            slot.priceFixed = priceFixed;
        } finally {
            ringBuffer.publish(seq);
        }
        return new PublishResult(true, seq, "ACCEPTED");
    }

    public long getProcessedCount() {
        return processedCount.get();
    }

    public long getRejectedCount() {
        return rejectedCount.get();
    }

    @PreDestroy
    public void shutdown() {
        disruptor.shutdown();
    }

    public record PublishResult(boolean accepted, long sequence, String reason) {
    }

    public static final class OrderSlot {
        long orderIdHash;
        long quantityFixed;
        long priceFixed;
    }
}
