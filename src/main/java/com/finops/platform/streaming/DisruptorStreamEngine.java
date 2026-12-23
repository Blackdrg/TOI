package com.finops.platform.streaming;

import com.lmax.disruptor.RingBuffer;
import com.lmax.disruptor.dsl.Disruptor;
import com.lmax.disruptor.util.DaemonThreadFactory;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

@Service
public class DisruptorStreamEngine {

    public record TickSnapshot(
            String symbol,
            BigDecimal price,
            BigDecimal bid,
            BigDecimal ask,
            long seq,
            long timestampMs,
            String source) {}

    private static final int HISTORY_LIMIT = 2048;

    private final Disruptor<TickEvent> disruptor;
    private final RingBuffer<TickEvent> ringBuffer;
    private final Map<String, TickSnapshot> latestBySymbol = new ConcurrentHashMap<>();
    private final Deque<TickSnapshot> history = new ArrayDeque<>(HISTORY_LIMIT);
    private final List<Consumer<TickSnapshot>> listeners = new CopyOnWriteArrayList<>();
    private final AtomicLong seqGen = new AtomicLong(0);

    public DisruptorStreamEngine() {
        this.disruptor = new Disruptor<>(TickEvent::new, 1024, DaemonThreadFactory.INSTANCE);
        this.disruptor.handleEventsWith((event, sequence, endOfBatch) -> {
            TickSnapshot snap = new TickSnapshot(
                    event.getSymbol(),
                    event.getPrice(),
                    event.getBid(),
                    event.getAsk(),
                    event.getSeq(),
                    event.getTimestampMs(),
                    event.getSource()
            );
            latestBySymbol.put(event.getSymbol(), snap);
            synchronized (history) {
                if (history.size() >= HISTORY_LIMIT) {
                    history.pollFirst();
                }
                history.addLast(snap);
            }
            for (Consumer<TickSnapshot> listener : listeners) {
                try {
                    listener.accept(snap);
                } catch (Exception ignored) {
                }
            }
        });
        this.ringBuffer = this.disruptor.start();
    }

    public long publish(String symbol, BigDecimal price, BigDecimal bid, BigDecimal ask) {
        return publish(symbol, price, bid, ask, "LIVE");
    }

    public long publish(String symbol, BigDecimal price, BigDecimal bid, BigDecimal ask, String source) {
        long seq = seqGen.incrementAndGet();
        long ts = System.currentTimeMillis();
        ringBuffer.publishEvent((event, sequence) -> event.set(symbol, price, bid, ask, seq, ts, source));
        return seq;
    }

    public Map<String, TickSnapshot> getLatestSnapshots() {
        return Map.copyOf(latestBySymbol);
    }

    public List<TickSnapshot> getTicksSince(long sinceSeq) {
        synchronized (history) {
            return history.stream()
                    .filter(t -> t.seq() > sinceSeq)
                    .toList();
        }
    }

    public void addListener(Consumer<TickSnapshot> listener) {
        listeners.add(listener);
    }

    public void removeListener(Consumer<TickSnapshot> listener) {
        listeners.remove(listener);
    }

    public long getCurrentSeq() {
        return seqGen.get();
    }

    @PreDestroy
    public void shutdown() {
        disruptor.shutdown();
    }
}
