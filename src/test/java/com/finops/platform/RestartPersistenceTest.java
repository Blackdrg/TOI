package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.connectors.FixOrderGateway;
import com.finops.platform.execution.ExecutionFillRepository;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.KillSwitchService;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.execution.OrderState;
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
import quickfix.SessionID;
import quickfix.field.AvgPx;
import quickfix.field.ClOrdID;
import quickfix.field.CumQty;
import quickfix.field.ExecID;
import quickfix.field.ExecType;
import quickfix.field.LastPx;
import quickfix.field.LastQty;
import quickfix.field.LeavesQty;
import quickfix.field.OrdStatus;
import quickfix.field.OrderID;
import quickfix.fix44.ExecutionReport;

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

    @Test
    void replayedFixFillAfterRestartPostsToLedgerOnlyOnce() throws Exception {
        String dbUrl = "jdbc:h2:mem:restart_fix_db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1";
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

        Instant t0 = Instant.parse("2026-12-17T09:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        SessionID sessionId = new SessionID("FIX.4.4", "FINOPS", "NASDAQ");
        ExecutionReport fixFillReport;
        String orderId;

        // Boot 1: submit order and process FIX partial fill
        try (ConfigurableApplicationContext ctx1 = new SpringApplicationBuilder(FinOpsPlatformApplication.class)
                .profiles("test")
                .run(args)) {
            var userRepo = ctx1.getBean(PlatformUserRepository.class);
            var enc = new BCryptPasswordEncoder();
            userRepo.save(new PlatformUser("admin1", enc.encode("p"), "ADMIN", "ALL", true, bt));
            userRepo.save(new PlatformUser("fix_trd", enc.encode("p"), "TRADER", "TENANT-1", true, bt));
            ctx1.getBean(InstrumentRepository.class).save(new Instrument("INST-FXR", "FXR", "US000000FXR1", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
            ctx1.getBean(AccountRepository.class).save(new Account("ACC-FXR", "Restart FIX Book", "USD", "TENANT-1", bt));
            ctx1.getBean(CounterpartyRepository.class).save(new Counterparty("NASDAQ", "NASDAQ", "5493001KJTIIGC8Y1R00", bt));

            var order = ctx1.getBean(OrderExecutionService.class).submitOrder(new OrderExecutionService.SubmitOrderCommand(
                    "CL-FXR-1", "ACC-FXR", "INST-FXR", Side.BUY,
                    new BigDecimal("100"), new BigDecimal("150.00"), new BigDecimal("150.00"),
                    new BigDecimal("150.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "fix_trd");
            orderId = order.getOrderId();

            fixFillReport = new ExecutionReport(
                    new OrderID(orderId),
                    new ExecID("EXEC-RST-ONCE-1"),
                    new ExecType(ExecType.PARTIAL_FILL),
                    new OrdStatus(OrdStatus.PARTIALLY_FILLED),
                    new quickfix.field.Side(quickfix.field.Side.BUY),
                    new LeavesQty(60.0),
                    new CumQty(40.0),
                    new AvgPx(150.0));
            fixFillReport.set(new ClOrdID("CL-FXR-1"));
            fixFillReport.set(new LastQty(40.0));
            fixFillReport.set(new LastPx(150.0));

            ctx1.getBean(FixOrderGateway.class).fromApp(fixFillReport, sessionId);
            assertThat(ctx1.getBean(ExecutionFillRepository.class).findByOrderIdOrderByTimestampEventTimeAsc(orderId)).hasSize(1);
            assertThat(ctx1.getBean(TradeRepository.class).findForAccountBitemporalReplay("ACC-FXR", Instant.now(), Instant.now())).hasSize(1);
        }

        // Boot 2: fresh context (in-memory Set is empty) -> replay exact same FIX ExecutionReport -> must NOT post a second fill or trade
        try (ConfigurableApplicationContext ctx2 = new SpringApplicationBuilder(FinOpsPlatformApplication.class)
                .profiles("test")
                .run(args)) {
            ctx2.getBean(FixOrderGateway.class).fromApp(fixFillReport, sessionId);
            assertThat(ctx2.getBean(ExecutionFillRepository.class).findByOrderIdOrderByTimestampEventTimeAsc(orderId)).hasSize(1);
            assertThat(ctx2.getBean(TradeRepository.class).findForAccountBitemporalReplay("ACC-FXR", Instant.now(), Instant.now())).hasSize(1);
            assertThat(ctx2.getBean(com.finops.platform.execution.ExecutionOrderRepository.class)
                    .findById(orderId).orElseThrow().getState()).isEqualTo(OrderState.PARTIALLY_FILLED);
        }
    }
}
