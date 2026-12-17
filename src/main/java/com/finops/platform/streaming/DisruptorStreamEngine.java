package com.finops.platform.streaming;

import com.lmax.disruptor.RingBuffer;
import com.lmax.disruptor.dsl.Disruptor;
import com.lmax.disruptor.util.DaemonThreadFactory;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class DisruptorStreamEngine {

    public record TickSnapshot(String symbol, double price, double bid, double ask, long seq, long timestampMs) {}

    private final Disruptor<TickEvent> disruptor;
    private final RingBuffer<TickEvent> ringBuffer;
    private final Map<String, TickSnapshot> latestBySymbol = new ConcurrentHashMap<>();
    private final AtomicLong seqGen = new AtomicLong(0);

    public DisruptorStreamEngine() {
        this.disruptor = new Disruptor<>(TickEvent::new, 1024, DaemonThreadFactory.INSTANCE);
        this.disruptor.handleEventsWith((event, sequence, endOfBatch) ->
                latestBySymbol.put(
                        event.getSymbol(),
                        new TickSnapshot(
                                event.getSymbol(),
                                event.getPrice(),
                                event.getBid(),
                                event.getAsk(),
                                event.getSeq(),
                                event.getTimestampMs()
                        )
                )
        );
        this.ringBuffer = this.disruptor.start();
    }

    public long publish(String symbol, double price, double bid, double ask) {
        long seq = seqGen.incrementAndGet();
        long ts = System.currentTimeMillis();
        ringBuffer.publishEvent((event, sequence) -> event.set(symbol, price, bid, ask, seq, ts));
        return seq;
    }

    public Map<String, TickSnapshot> getLatestSnapshots() {
        return Map.copyOf(latestBySymbol);
    }

    public long getCurrentSeq() {
        return seqGen.get();
    }

    @PreDestroy
    public void shutdown() {
        disruptor.shutdown();
    }
}
