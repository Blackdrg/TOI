package com.finops.platform.streaming;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DisruptorStreamEngineTest {

    @Test
    void publishesAndRetainsLatestTickSnapshot() throws InterruptedException {
        DisruptorStreamEngine engine = new DisruptorStreamEngine();
        try {
            long seq = engine.publish("NVDA", 139.25, 139.20, 139.30);
            assertEquals(1L, seq);

            // Wait briefly for Disruptor consumer thread
            Thread.sleep(50);
            var snapshots = engine.getLatestSnapshots();
            assertTrue(snapshots.containsKey("NVDA"));
            assertEquals(139.25, snapshots.get("NVDA").price(), 0.001);
        } finally {
            engine.shutdown();
        }
    }
}
