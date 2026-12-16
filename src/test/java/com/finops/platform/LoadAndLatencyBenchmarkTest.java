package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.execution.KillSwitchService;
import com.finops.platform.execution.LowLatencyOrderPipeline;
import com.finops.platform.ledger.LedgerReplayService;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.Trade;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 5x-10x peak volume load and latency tests for low-latency order handling and ledger replay.
 */
class LoadAndLatencyBenchmarkTest {

    @Test
    void sustains50kDisruptorEventsAnd10kTradeReplayWithinLatencyTargets() throws InterruptedException {
        var killSwitch = new KillSwitchService();
        var pipeline = new LowLatencyOrderPipeline(killSwitch);
        try {
            int orderEvents = 50_000;
            long startNs = System.nanoTime();
            for (int i = 0; i < orderEvents; i++) {
                while (!pipeline.tryPublishRaw(i, 100_0000L, 195_2500L).accepted()) {
                    Thread.onSpinWait();
                }
            }
            long deadline = System.currentTimeMillis() + 5000;
            while (pipeline.getProcessedCount() < orderEvents && System.currentTimeMillis() < deadline) {
                Thread.sleep(1);
            }
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000;
            assertThat(pipeline.getProcessedCount()).isEqualTo(orderEvents);
            assertThat(elapsedMs).isLessThan(5000);
        } finally {
            pipeline.shutdown();
        }

        // 10,000-trade ledger replay benchmark
        Instant now = Instant.parse("2026-12-16T15:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(now, now);
        List<Trade> trades = new ArrayList<>(10_000);
        for (int i = 0; i < 10_000; i++) {
            trades.add(new Trade(
                    "T-" + i, "ACC-LOAD", "INST-AAPL", "CP-1",
                    (i % 2 == 0) ? Side.BUY : Side.SELL,
                    new BigDecimal("10.00000000"), new BigDecimal("195.00000000"), new BigDecimal("1950.0000"),
                    "USD", LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 17),
                    "LOAD", "CASH_EQUITY_V1", null, bt));
        }
        long replayStart = System.nanoTime();
        var positions = LedgerReplayService.aggregate(trades, now, now);
        long replayMs = (System.nanoTime() - replayStart) / 1_000_000;
        assertThat(positions).hasSize(1);
        assertThat(positions.getFirst().netQuantity()).isEqualByComparingTo("0");
        assertThat(replayMs).isLessThan(2000);
    }
}
