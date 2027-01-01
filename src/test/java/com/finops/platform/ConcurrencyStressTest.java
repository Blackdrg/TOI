package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.chat.IbChatChannel;
import com.finops.platform.chat.IbChatService;
import com.finops.platform.execution.DemoExecutionVenueService;
import com.finops.platform.reconciliation.ThreeFileReconciliationService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ConcurrencyStressTest {

    @Autowired
    private ThreeFileReconciliationService threeFileService;

    @Autowired
    private DemoExecutionVenueService demoVenueService;

    @Autowired
    private IbChatService ibChatService;

    @Test
    void concurrentThreeFileReconciliationBatchesPreserveExactCounts() throws Exception {
        String header = "tradeRef,accountId,instrumentId,side,quantity,price,currency\n";
        String internalCsv = header + "TRD-1,ACC-1,AAPL,BUY,100,180.00,USD\nTRD-2,ACC-1,MSFT,SELL,50,400.00,USD\n";
        String custodianCsv = header + "TRD-1,ACC-1,AAPL,BUY,100,180.00,USD\nTRD-2,ACC-1,MSFT,SELL,45,400.00,USD\n";
        String clearingCsv = header + "TRD-1,ACC-1,AAPL,BUY,100,180.00,USD\nTRD-2,ACC-1,MSFT,SELL,50,400.00,USD\n";

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Callable<ThreeFileReconciliationService.ThreeFileBatchResult>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final int idx = i;
                tasks.add(() -> threeFileService.importAndReconcile(
                        new MockMultipartFile("internalLedgerFile", "i.csv", "text/csv", internalCsv.getBytes(StandardCharsets.UTF_8)),
                        new MockMultipartFile("custodianFile", "c.csv", "text/csv", custodianCsv.getBytes(StandardCharsets.UTF_8)),
                        new MockMultipartFile("clearingFile", "cl.csv", "text/csv", clearingCsv.getBytes(StandardCharsets.UTF_8)),
                        BigDecimal.ZERO,
                        new BigDecimal("0.01"),
                        "stress_actor_" + idx));
            }
            List<Future<ThreeFileReconciliationService.ThreeFileBatchResult>> futures = pool.invokeAll(tasks);
            for (Future<ThreeFileReconciliationService.ThreeFileBatchResult> f : futures) {
                var res = f.get();
                assertThat(res.totalRecords()).isEqualTo(2);
                assertThat(res.matchedCount()).isEqualTo(1);
                assertThat(res.breakCount()).isEqualTo(1);
            }
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void concurrentIbChatWritesPreserveAllMessages() throws Exception {
        IbChatChannel channel = ibChatService.createChannel("TENANT-STRESS", "Stress Desk", "DESK", "stress_lead");
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Callable<String>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final int idx = i;
                tasks.add(() -> ibChatService.sendMessage(
                        "TENANT-STRESS", channel.getChannelId(), "user_" + idx, "Msg " + idx, "AAPL").getMessageId());
            }
            List<Future<String>> futures = pool.invokeAll(tasks);
            for (Future<String> f : futures) {
                assertThat(f.get()).startsWith("MSG-");
            }
        } finally {
            pool.shutdown();
        }

        var page = ibChatService.getMessages("TENANT-STRESS", channel.getChannelId(), PageRequest.of(0, 50));
        assertThat(page.totalElements()).isEqualTo(threads);
    }

    @Test
    void concurrentDemoVenueSlicingPreservesBigDecimalSumInvariant() throws Exception {
        int threads = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        BigDecimal targetQty = new BigDecimal("1234.5678");
        try {
            List<Callable<BigDecimal>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final String orderId = "ORD-STRESS-" + i;
                tasks.add(() -> demoVenueService.computeDeterministicSlices(orderId, targetQty)
                        .stream()
                        .reduce(BigDecimal.ZERO, BigDecimal::add));
            }
            for (Future<BigDecimal> f : pool.invokeAll(tasks)) {
                assertThat(f.get()).isEqualByComparingTo("1234.56780000");
            }
        } finally {
            pool.shutdown();
        }
    }
}
