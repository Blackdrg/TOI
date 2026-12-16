package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.execution.OrderState;
import com.finops.platform.ledger.LedgerReplayService;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class ConcurrencyStressTest {

    @Autowired
    private TradeIngestionService tradeService;

    @Autowired
    private LedgerReplayService replayService;

    @Autowired
    private OrderExecutionService executionService;

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private InstrumentRepository instrumentRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @Test
    void sustainsConcurrentTradeBookingsOrderSubmissionsAndAuditVerification() throws InterruptedException {
        Instant t0 = Instant.parse("2026-12-16T12:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        instrumentRepository.save(new Instrument("INST-CONC", "CONC", "US0000000099", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        accountRepository.save(new Account("ACC-CONC", "Concurrency Book", "USD", "TENANT-1", bt));
        counterpartyRepository.save(new Counterparty("CP-CONC", "Concurrency Broker", "5493001KJTIIGC8Y1R88", bt));

        int threads = 8;
        int opsPerThread = 5;
        var pool = Executors.newFixedThreadPool(threads);
        var latch = new CountDownLatch(threads);
        AtomicInteger failures = new AtomicInteger(0);

        for (int t = 0; t < threads; t++) {
            final int tid = t;
            pool.submit(() -> {
                try {
                    for (int i = 0; i < opsPerThread; i++) {
                        tradeService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                                "TRD-CONC-" + tid + "-" + i, "ACC-CONC", "INST-CONC", "CP-CONC", Side.BUY,
                                new BigDecimal("10"), new BigDecimal("100.00"), t0.plusSeconds(i), "CONC", null),
                                "IDEM-CONC-" + tid + "-" + i, null, "trader1");

                        var order = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                                "CLI-CONC-" + tid + "-" + i, "ACC-CONC", "INST-CONC", Side.BUY,
                                new BigDecimal("10"), new BigDecimal("100.00"), new BigDecimal("100.00"),
                                new BigDecimal("100.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
                        if (order.getState() != OrderState.OPEN) {
                            failures.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    failures.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }
        assertThat(latch.await(30, TimeUnit.SECONDS)).isTrue();
        pool.shutdown();

        assertThat(failures.get()).isZero();
        var positions = replayService.replayAccountPositions("ACC-CONC", t0.plusSeconds(60), Instant.now());
        assertThat(positions).hasSize(1);
        assertThat(positions.getFirst().netQuantity()).isEqualByComparingTo(String.valueOf(threads * opsPerThread * 10));
        assertThat(auditLogService.verifyChain().valid()).isTrue();
    }
}
