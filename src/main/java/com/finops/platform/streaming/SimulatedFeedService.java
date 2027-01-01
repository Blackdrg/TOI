package com.finops.platform.streaming;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import jakarta.annotation.PreDestroy;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Deterministic, seeded SIMULATED market data feed for testing and benchmarking
 * with configurable symbol count and tick rate. All emitted ticks are labelled
 * {@code source="SIMULATED"}.
 */
@Service
@Profile("demo")
public class SimulatedFeedService {

    private final DisruptorStreamEngine engine;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "simulated-feed");
        t.setDaemon(true);
        return t;
    });
    private ScheduledFuture<?> activeTask;

    public SimulatedFeedService(DisruptorStreamEngine engine) {
        this.engine = engine;
    }

    @jakarta.annotation.PostConstruct
    public void initDemoFeed() {
        start(42L, 10, 5);
    }

    public synchronized void start(long seed, int symbolCount, int ticksPerSecond) {
        stop();
        if (symbolCount <= 0 || ticksPerSecond <= 0) {
            return;
        }
        Random rng = new Random(seed);
        String[] symbols = new String[symbolCount];
        BigDecimal[] prices = new BigDecimal[symbolCount];
        String[] defaultSymbols = {"NVDA", "AAPL", "MSFT", "TSLA", "AMZN", "GOOGL", "META", "JPM", "GS", "SPY"};
        for (int i = 0; i < symbolCount; i++) {
            symbols[i] = i < defaultSymbols.length ? defaultSymbols[i] : "SIM" + String.format("%04d", i);
            prices[i] = BigDecimal.valueOf(50.0 + rng.nextDouble() * 450.0).setScale(4, RoundingMode.HALF_UP);
        }
        long periodMicros = Math.max(100L, 1_000_000L / ticksPerSecond);
        final int[] idx = {0};
        activeTask = scheduler.scheduleAtFixedRate(() -> {
            int i = idx[0]++ % symbolCount;
            BigDecimal delta = BigDecimal.valueOf((rng.nextDouble() - 0.5) * 0.5).setScale(4, RoundingMode.HALF_UP);
            BigDecimal next = prices[i].add(delta).max(new BigDecimal("1.0000"));
            prices[i] = next;
            BigDecimal spread = new BigDecimal("0.0100");
            engine.publish(symbols[i], next, next.subtract(spread), next.add(spread), "SIMULATED");
        }, 0, periodMicros, TimeUnit.MICROSECONDS);
    }

    public synchronized void stop() {
        if (activeTask != null) {
            activeTask.cancel(false);
            activeTask = null;
        }
    }

    @PreDestroy
    public void shutdown() {
        stop();
        scheduler.shutdownNow();
    }
}
