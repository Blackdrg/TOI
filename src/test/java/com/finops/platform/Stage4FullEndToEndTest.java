package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.dataquality.DataCleaningService;
import com.finops.platform.dataquality.FileFormat;
import com.finops.platform.dataquality.InstrumentIdentifier;
import com.finops.platform.dataquality.InstrumentIdentifierRepository;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.LocalExchangeSimulator;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.ledger.LedgerReplayService;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.reconciliation.ExternalConfirmation;
import com.finops.platform.reconciliation.ReconciliationEngineService;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import com.finops.platform.risk.ExposureService;
import com.finops.platform.risk.RiskManagementService;
import com.finops.platform.risk.VarMethod;
import com.finops.platform.surveillance.SurveillanceDetector;
import com.finops.platform.surveillance.SurveillanceService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Full end-to-end platform proof:
 * ingest & clean -> trade -> reconcile -> risk -> surveillance -> order -> fill -> ledger -> audit verify.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class Stage4FullEndToEndTest {

    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private CounterpartyRepository counterpartyRepository;
    @Autowired private InstrumentIdentifierRepository identifierRepository;
    @Autowired private DataCleaningService dataCleaningService;
    @Autowired private TradeIngestionService tradeService;
    @Autowired private ReconciliationEngineService reconService;
    @Autowired private ExposureService exposureService;
    @Autowired private RiskManagementService riskService;
    @Autowired private SurveillanceService surveillanceService;
    @Autowired private OrderExecutionService executionService;
    @Autowired private LocalExchangeSimulator exchangeSimulator;
    @Autowired private LedgerReplayService replayService;
    @Autowired private AuditLogService auditLogService;

    @Test
    void provesFullEndToEndLifecycleAcrossAllModules() {
        Instant t0 = Instant.parse("2026-12-16T14:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);

        instrumentRepository.save(new Instrument("INST-E2E", "E2E", "US9999999991", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        accountRepository.save(new Account("ACC-E2E", "E2E Book", "USD", "TENANT-1", bt));
        counterpartyRepository.save(new Counterparty("CP-E2E", "E2E Broker", "5493001KJTIIGC8Y1R55", bt));
        counterpartyRepository.save(new Counterparty("NASDAQ", "NASDAQ Exchange", "5493001KJTIIGC8Y1R00", bt));
        identifierRepository.save(new InstrumentIdentifier(
                "MAP-E2E-ISIN", "INST-E2E", "ISIN", "US9999999991", LocalDate.of(2020, 1, 1), null, bt));

        // 1. Ingest & clean market data
        String csv = "idType,identifier,price,currency,eventTime\nISIN,US9999999991,100.00,USD,2026-12-16T14:00:00Z\n";
        var ingest = dataCleaningService.ingestPriceFile(
                "PRIMARY_EXCHANGE", FileFormat.CSV, "e2e.csv", csv.getBytes(StandardCharsets.UTF_8), t0, "ops_maker");
        assertThat(ingest.validCount()).isEqualTo(1);
        BigDecimal cleanPrice = ingest.prices().getFirst().getAdjustedPrice();

        // 2. Book trade
        tradeService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-E2E-1", "ACC-E2E", "INST-E2E", "CP-E2E", Side.BUY,
                new BigDecimal("100"), cleanPrice, t0, "OMS", null), "IDEM-E2E-1", null, "trader1");

        // 3. Reconcile against external confirmation
        reconService.ingestConfirmation(new ExternalConfirmation(
                "CONF-E2E-1", "EXT-E2E-1", "CUSTODIAN", "ACC-E2E", "INST-E2E", "CP-E2E", Side.BUY,
                new BigDecimal("100"), cleanPrice, "USD",
                LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 17), "DTC-1", bt), "ops_maker");
        var reconSummary = reconService.runReconciliation("ops_maker");
        assertThat(reconSummary.exactMatches()).isGreaterThanOrEqualTo(1);

        // 4. Risk exposure & VaR
        var exposure = exposureService.evaluateAccount("ACC-E2E", Instant.now(), Map.of("INST-E2E", new BigDecimal("102.00")));
        assertThat(exposure.grossExposure()).isEqualByComparingTo("10200.0000");
        var varRun = riskService.runAndPersistVar("ACC-E2E", VarMethod.MONTE_CARLO, 10200.0,
                new double[]{-0.01, 0.01, -0.02, 0.015, -0.005, 0.008, -0.012, 0.009, -0.007, 0.011},
                0.99, 1, 42L, 1000, "USD", "compliance1");
        assertThat(varRun.getVarAmount()).isGreaterThan(BigDecimal.ZERO);

        // 5. Surveillance scan (legitimate order -> 0 false alerts)
        var cases = surveillanceService.runSurveillance(List.of(
                new SurveillanceDetector.OrderEvent("O-E2E", "ACC-E2E", "INST-E2E", "TR1", Side.BUY,
                        new BigDecimal("100"), cleanPrice, "FILL", false, t0)),
                List.of(100.0, 105.0, 98.0, 102.0), LocalTime.of(21, 0), 3.0, "compliance1");
        assertThat(cases).isEmpty();

        // 6. Order -> Simulate Fill -> Verify Fill Posted to Ledger
        var order = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "CLI-E2E-1", "ACC-E2E", "INST-E2E", Side.BUY,
                new BigDecimal("50"), new BigDecimal("102.00"), new BigDecimal("100.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        exchangeSimulator.simulateFill(order.getOrderId(), "NASDAQ", new BigDecimal("50"), new BigDecimal("101.00"), "trader1");

        var replayed = replayService.replayAccountPositions("ACC-E2E", Instant.now(), Instant.now());
        assertThat(replayed).hasSize(1);
        assertThat(replayed.getFirst().netQuantity()).isEqualByComparingTo("150");

        // 7. Audit chain integrity end-to-end
        assertThat(auditLogService.verifyChain().valid()).isTrue();
    }
}
