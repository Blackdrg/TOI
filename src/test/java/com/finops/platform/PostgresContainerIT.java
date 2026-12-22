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
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Tag("postgres")
@Testcontainers
@SpringBootTest
@Import(TestUserBootstrap.class)
class PostgresContainerIT {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired private AuditLogService auditLogService;
    @Autowired private OrderExecutionService executionService;
    @Autowired private TradeIngestionService tradeIngestionService;
    @Autowired private LedgerReplayService replayService;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private CounterpartyRepository counterpartyRepository;
    @Autowired private com.finops.platform.security.PlatformUserRepository userRepository;
    @Autowired private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Test
    void flywayV1ThroughV17MigrateAndAuditChainVerifiesOnRealPostgres17() {
        Integer v15Tables = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_name IN ('workspace_layouts', 'user_command_history')",
                Integer.class);
        assertThat(v15Tables).isEqualTo(2);
        Integer v17Cols = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'platform_users' AND column_name IN ('mfa_failure_count', 'mfa_locked_until', 'last_totp_step')",
                Integer.class);
        assertThat(v17Cols).isEqualTo(3);
        auditLogService.record("pg-smoke", "SMOKE_TEST", "SYSTEM", "1", "ok", Instant.now());
        var result = auditLogService.verifyChain();
        assertThat(result.valid()).isTrue();
    }

    @Test
    void sustainsConcurrentOrdersAndBitemporalReplayOnRealPostgres17() throws InterruptedException {
        Instant t0 = Instant.parse("2026-12-17T10:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        if (!userRepository.existsById("trader1")) {
            userRepository.save(new com.finops.platform.security.PlatformUser(
                    "trader1", passwordEncoder.encode("change-me-trader"), "TRADER", "TENANT-1", true, bt));
        }
        if (!userRepository.existsById("admin1")) {
            userRepository.save(new com.finops.platform.security.PlatformUser(
                    "admin1", passwordEncoder.encode("change-me-admin"), "ADMIN", "ALL", true, bt));
        }
        instrumentRepository.save(new Instrument("INST-PG", "PG", "US0000000PG1", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        accountRepository.save(new Account("ACC-PG", "Postgres Book", "USD", "TENANT-1", bt));
        counterpartyRepository.save(new Counterparty("CP-PG", "Broker PG", "5493001KJTIIGC8Y1RPG", bt));

        int threads = 4;
        int ops = 5;
        var pool = Executors.newFixedThreadPool(threads);
        var latch = new CountDownLatch(threads);
        AtomicInteger failures = new AtomicInteger(0);

        for (int t = 0; t < threads; t++) {
            final int tid = t;
            pool.submit(() -> {
                try {
                    for (int i = 0; i < ops; i++) {
                        var order = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                                "PG-ORD-" + tid + "-" + i + "-" + UUID.randomUUID(),
                                "ACC-PG", "INST-PG", Side.BUY,
                                BigDecimal.TEN, new BigDecimal("100"), new BigDecimal("100"),
                                new BigDecimal("100"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
                        if (order.getState() != OrderState.OPEN) {
                            failures.incrementAndGet();
                        }
                        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                                "PG-TRD-" + tid + "-" + i + "-" + UUID.randomUUID(),
                                "ACC-PG", "INST-PG", "CP-PG", Side.BUY,
                                BigDecimal.TEN, new BigDecimal("100"), t0.plusSeconds(i), "OMS", null), "trader1");
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    failures.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }
        assertThat(latch.await(30, TimeUnit.SECONDS)).isTrue();
        pool.shutdown();

        assertThat(failures.get()).isZero();
        var positions = replayService.replayAccountPositions("ACC-PG", t0.plusSeconds(60), Instant.now());
        assertThat(positions).hasSize(1);
        assertThat(positions.getFirst().netQuantity()).isEqualByComparingTo(String.valueOf(threads * ops * 10));
        assertThat(auditLogService.verifyChain().valid()).isTrue();
    }
}
