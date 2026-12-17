package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.execution.KillSwitchService;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.ledger.TradeRepository;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.PlatformUserRepository;
import com.finops.platform.workflow.ApprovalRequestRepository;
import com.finops.platform.workflow.ApprovalStatus;
import com.finops.platform.workflow.MakerCheckerService;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Verifies that persisted state (kill switch, trades, pending approvals, audit chain)
 * survives full application context shutdown and restart.
 */
class RestartPersistenceTest {

    @Test
    void killSwitchTradesApprovalsAndAuditChainSurviveApplicationRestart() {
        String dbUrl = "jdbc:h2:mem:restart_test_db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1";
        String[] args = {
            "--server.port=0",
            "--FINOPS_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "--spring.datasource.url=" + dbUrl,
            "--spring.datasource.username=sa",
            "--spring.datasource.password=",
            "--spring.datasource.driver-class-name=org.h2.Driver",
            "--spring.jpa.hibernate.ddl-auto=validate",
            "--spring.flyway.enabled=true",
            "--spring.task.scheduling.enabled=false"
        };

        Instant t0 = Instant.parse("2026-12-16T09:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);

        // Boot 1: write state, activate kill switch, then shut down
        try (ConfigurableApplicationContext ctx1 = new SpringApplicationBuilder(FinOpsPlatformApplication.class)
                .profiles("test")
                .run(args)) {
            var userRepo = ctx1.getBean(PlatformUserRepository.class);
            var enc = new BCryptPasswordEncoder();
            userRepo.save(new PlatformUser("rst_trader", enc.encode("p"), "TRADER", "TENANT-1", true, bt));
            ctx1.getBean(InstrumentRepository.class).save(new Instrument("INST-RST", "RST", "US000000RST1", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
            ctx1.getBean(AccountRepository.class).save(new Account("ACC-RST", "Restart Book", "USD", "TENANT-1", bt));
            ctx1.getBean(CounterpartyRepository.class).save(new Counterparty("CP-RST", "Broker RST", "5493001KJTIIGC8Y1R01", bt));

            ctx1.getBean(TradeIngestionService.class).recordTrade(new TradeIngestionService.RecordTradeCommand(
                    "TRD-RST-1", "ACC-RST", "INST-RST", "CP-RST", Side.BUY,
                    BigDecimal.TEN, new BigDecimal("100.00"), t0, "OMS", null), "rst_trader");
            ctx1.getBean(KillSwitchService.class).activateKillSwitch();
            ctx1.getBean(MakerCheckerService.class).submit("TRADE_CANCEL", "TRD-RST-1", "Restart test", "rst_trader");
        }

        // Boot 2: fresh context against same DB -> verify all state persisted
        try (ConfigurableApplicationContext ctx2 = new SpringApplicationBuilder(FinOpsPlatformApplication.class)
                .profiles("test")
                .run(args)) {
            assertThat(ctx2.getBean(KillSwitchService.class).status().killSwitchActive()).isTrue();
            assertThat(ctx2.getBean(TradeRepository.class).findByTradeIdOrderByLedgerSeqAsc("TRD-RST-1")).hasSize(1);
            assertThat(ctx2.getBean(ApprovalRequestRepository.class)
                    .findByStatusOrderByTimestampRecordedTimeAsc(ApprovalStatus.PENDING))
                    .extracting("entityId").contains("TRD-RST-1");
            assertThat(ctx2.getBean(AuditLogService.class).verifyChain().valid()).isTrue();
            ctx2.getBean(KillSwitchService.class).resetKillSwitch();
        }
    }
}
