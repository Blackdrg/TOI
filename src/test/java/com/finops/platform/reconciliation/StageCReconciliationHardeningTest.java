package com.finops.platform.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.TestUserBootstrap;
import com.finops.platform.common.BitemporalTimestamp;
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
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class StageCReconciliationHardeningTest {

    @Autowired
    private TradeIngestionService tradeService;

    @Autowired
    private ReconciliationEngineService engineService;

    @Autowired
    private CashAndPositionReconciliationService statementReconService;

    @Autowired
    private FailRiskModelService failRiskModelService;

    @Autowired
    private ReconciliationExceptionRepository exceptionRepository;

    @Autowired
    private ReconciliationEscalationScheduler escalationScheduler;

    @Autowired
    private InstrumentRepository instrumentRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @Test
    void matchesManyToOneReconcilesCashAndPositionsPersistsModelAndEscalates() {
        Instant t0 = Instant.parse("2026-12-16T10:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        instrumentRepository.save(new Instrument("INST-C1", "GOOG", "US02079K3059", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        accountRepository.save(new Account("ACC-C1", "Stage C Book", "USD", "TENANT-1", bt));
        counterpartyRepository.save(new Counterparty("CP-C1", "Broker C", "5493001KJTIIGC8Y1R33", bt));

        // Two internal trades (60 + 40 = 100 @ 180.00) matching ONE external confirmation (100 @ 180.00)
        tradeService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-C-1", "ACC-C1", "INST-C1", "CP-C1", Side.BUY,
                new BigDecimal("60"), new BigDecimal("180.00"), t0, "OMS", null), "trader1");
        tradeService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-C-2", "ACC-C1", "INST-C1", "CP-C1", Side.BUY,
                new BigDecimal("40"), new BigDecimal("180.00"), t0.plusSeconds(10), "OMS", null), "trader1");

        engineService.ingestConfirmation(new ExternalConfirmation(
                "CONF-N1", "EXT-N1", "CUSTODIAN", "ACC-C1", "INST-C1", "CP-C1", Side.BUY,
                new BigDecimal("100"), new BigDecimal("180.00"), "USD",
                LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 17), "DTC-1", bt), "ops_maker");

        var summary = engineService.runReconciliation("ops_maker");
        assertThat(summary.manyToOneMatches()).isEqualTo(1);

        // Position & cash statement reconciliation (1 match + 1 break)
        Instant afterTrades = Instant.now();
        var posRes = statementReconService.reconcilePositions("ACC-C1", afterTrades, List.of(
                new CashAndPositionReconciliationService.ExternalPositionLine("STMT-1", "INST-C1", new BigDecimal("100"), "USD"),
                new CashAndPositionReconciliationService.ExternalPositionLine("STMT-2", "INST-OTHER", new BigDecimal("25"), "USD")),
                "ops_maker");
        assertThat(posRes.matchedCount()).isEqualTo(1);
        assertThat(posRes.breakCount()).isEqualTo(1);

        var cashRes = statementReconService.reconcileCash("ACC-C1", LocalDate.of(2026, 12, 17), List.of(
                new CashAndPositionReconciliationService.ExternalCashLine("CASH-1", "USD", new BigDecimal("-18000.0000"))),
                "ops_maker");
        assertThat(cashRes.matchedCount()).isEqualTo(1);

        // Train & persist fail-risk model from labelled CSV dataset, then reload
        String csv = """
                hasBreak,missingSsi,largeNotional,nearSettlement,counterpartyFailRate,failed
                false,false,false,false,0.01,false
                true,true,true,true,0.45,true
                true,true,false,true,0.30,true
                false,false,false,true,0.02,false
                """;
        var v1 = failRiskModelService.trainAndPersistFromCsv(csv, 0.2, 40, "ops_checker");
        assertThat(v1.getVersionNumber()).isGreaterThanOrEqualTo(1);
        assertThat(v1.isActive()).isTrue();
        failRiskModelService.reloadFromDatabase();
        var pred = failRiskModelService.predict(new FailRiskPredictor.FailFeatures(true, true, true, true, 0.45));
        assertThat(pred.probability()).isGreaterThan(0.7);

        // Escalate overdue exception
        exceptionRepository.save(new ReconciliationException(
                "EXC-OVERDUE-1", BreakType.TIMING, "T-OLD", "C-OLD", "ops_maker",
                Instant.now().minusSeconds(60), 0.5, "Past SLA", BigDecimal.ZERO, BigDecimal.ZERO,
                "USD", "Escalate", bt));
        int escalated = escalationScheduler.escalateOverdueExceptions();
        assertThat(escalated).isGreaterThanOrEqualTo(1);
        assertThat(exceptionRepository.findById("EXC-OVERDUE-1").orElseThrow().getStatus())
                .isEqualTo(ExceptionStatus.ESCALATED);
    }
}
