package com.finops.platform.execution;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LowLatencyOrderPipelineTest {

    @Test
    void processesPreAllocatedRingBufferEventsAndRespectsKillSwitch() throws InterruptedException {
        var killSwitch = new KillSwitchService();
        var pipeline = new LowLatencyOrderPipeline(killSwitch);
        try {
            for (int i = 0; i < 100; i++) {
                pipeline.publish(i, 100_0000L, 195_2500L);
            }
            long deadline = System.currentTimeMillis() + 3000;
            while (pipeline.getProcessedCount() < 100 && System.currentTimeMillis() < deadline) {
                Thread.sleep(5);
            }
            assertThat(pipeline.getProcessedCount()).isEqualTo(100);

            killSwitch.activateKillSwitch();
            for (int i = 100; i < 110; i++) {
                var res = pipeline.tryPublishRaw(i, 100_0000L, 195_2500L);
                assertThat(res.accepted()).isFalse();
            }
            deadline = System.currentTimeMillis() + 3000;
            while (pipeline.getRejectedCount() < 10 && System.currentTimeMillis() < deadline) {
                Thread.sleep(5);
            }
            assertThat(pipeline.getRejectedCount()).isEqualTo(10);
        } finally {
            pipeline.shutdown();
        }
    }
}
