package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.MissingDataException;
import com.finops.platform.ledger.CostBasisAndPnlService;
import com.finops.platform.ledger.FxConversionService;
import com.finops.platform.ledger.FxRate;
import com.finops.platform.ledger.FxRateRepository;
import com.finops.platform.ledger.DividendEntitlementService;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.Trade;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.CorporateAction;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import com.finops.platform.referencedata.SettlementDateCalculator;
import com.finops.platform.security.AesGcmEncryptionService;
import com.finops.platform.security.TenantAccessService;
import com.finops.platform.security.TotpMfaService;
import com.finops.platform.security.UserManagementService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class StageAFoundationHardeningTest {

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private TradeIngestionService tradeIngestionService;

    @Autowired
    private CostBasisAndPnlService costBasisAndPnlService;

    @Autowired
    private com.finops.platform.workflow.MakerCheckerService makerCheckerService;

    @Autowired
    private com.finops.platform.ledger.TradeRepository tradeRepository;

    @Autowired
    private tools.jackson.databind.ObjectMapper objectMapper;

    @Autowired
    private FxRateRepository fxRateRepository;

    @Autowired
    private FxConversionService fxConversionService;

    @Autowired
    private DividendEntitlementService dividendService;

    @Autowired
    private SettlementDateCalculator settlementDateCalculator;

    @Autowired
    private TotpMfaService totpMfaService;

    @Autowired
    private TenantAccessService tenantAccessService;

    @Autowired
    private UserManagementService userManagementService;

    @Autowired
    private InstrumentRepository instrumentRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @Test
    void auditChainRemainsValidUnderConcurrentWrites() throws InterruptedException {
        int threads = 12;
        int eventsPerThread = 5;
        var pool = Executors.newFixedThreadPool(threads);
        var latch = new CountDownLatch(threads);

        for (int t = 0; t < threads; t++) {
            final int tid = t;
            pool.submit(() -> {
                try {
                    for (int i = 0; i < eventsPerThread; i++) {
                        auditLogService.record("worker-" + tid, "CONCURRENT_TEST", "SYSTEM", tid + "-" + i, "p", Instant.now());
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        assertThat(latch.await(15, TimeUnit.SECONDS)).isTrue();
        pool.shutdown();

        var verification = auditLogService.verifyChain();
        assertThat(verification.valid()).isTrue();
        assertThat(verification.totalEvents()).isGreaterThanOrEqualTo(threads * eventsPerThread);
    }

    @Test
    void supportsIdempotencyCancelAmendFifoPnlFxAndDividends() {
        Instant t0 = Instant.parse("2026-12-01T10:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);

        instrumentRepository.save(new Instrument("INST-UK-BP", "BP.", "GB0007980591", "CASH_EQUITY", "GBP", "UK_CASH_EQUITY", bt));
        accountRepository.save(new Account("ACC-UK-1", "UK Equity Book", "GBP", "TENANT-1", bt));
        counterpartyRepository.save(new Counterparty("CP-UK-1", "London Broker", "5493001KJTIIGC8Y1R22", bt));

        // 1. Idempotency key returns same trade
        var cmd1 = new TradeIngestionService.RecordTradeCommand(
                "TRD-UK-1", "ACC-UK-1", "INST-UK-BP", "CP-UK-1", Side.BUY,
                new BigDecimal("100"), new BigDecimal("5.00"), t0, "OMS", null);
        Trade first = tradeIngestionService.recordTrade(cmd1, "IDEM-UK-1", null, "trader1");
        Trade second = tradeIngestionService.recordTrade(cmd1, "IDEM-UK-1", null, "trader1");
        assertThat(second.getLedgerSeq()).isEqualTo(first.getLedgerSeq());

        // 2. UK T+2 settlement skipping UK bank holiday 2026-12-25 and 2026-12-28
        LocalDate ukSettle = settlementDateCalculator.calculateSettlementDate(LocalDate.of(2026, 12, 24), "UK_CASH_EQUITY");
        assertThat(ukSettle).isEqualTo(LocalDate.of(2026, 12, 30));

        // 3. Amend trade via maker-checker to qty 120 @ 5.10
        var amendCmd = new TradeIngestionService.RecordTradeCommand(
                "TRD-UK-1-AMD", "ACC-UK-1", "INST-UK-BP", "CP-UK-1", Side.BUY,
                new BigDecimal("120"), new BigDecimal("5.10"), t0.plusSeconds(60), "OMS", null);
        var amendApproval = makerCheckerService.submit(
                "TRADE_AMEND", "TRD-UK-1", objectMapper.writeValueAsString(amendCmd), "ops_maker");
        makerCheckerService.decide(amendApproval.getRequestId(), true, "ops_checker", "Size correction");
        Trade amended = tradeRepository.findByTradeIdOrderByLedgerSeqAsc("TRD-UK-1-AMD").getFirst();
        assertThat(amended.getAmendedFromTradeId()).isEqualTo("TRD-UK-1");

        // 4. FIFO P&L
        var tBuy1 = new Trade("F1", "A", "I", "C", Side.BUY, new BigDecimal("100"), new BigDecimal("10.00"),
                new BigDecimal("1000.00"), "USD", LocalDate.now(), LocalDate.now(), "OMS", "V1", null, bt);
        var tSell1 = new Trade("F2", "A", "I", "C", Side.SELL, new BigDecimal("40"), new BigDecimal("12.00"),
                new BigDecimal("480.00"), "USD", LocalDate.now(), LocalDate.now(), "OMS", "V1", null, bt);
        var pnl = costBasisAndPnlService.calculateFifo(List.of(tBuy1, tSell1), new BigDecimal("13.00"));
        assertThat(pnl.openQuantity()).isEqualByComparingTo("60");
        assertThat(pnl.realisedPnl()).isEqualByComparingTo("80.0000");
        assertThat(pnl.unrealisedPnl()).isEqualByComparingTo("180.0000");

        // 5. FX conversion & missing rate fail-fast
        fxRateRepository.save(new FxRate("FX-GBP-USD", "GBP", "USD", new BigDecimal("1.27000000"),
                LocalDate.of(2026, 12, 1), "BOE", bt));
        BigDecimal usdVal = fxConversionService.convert(new BigDecimal("100.00"), "GBP", "USD", LocalDate.of(2026, 12, 1), 2);
        assertThat(usdVal).isEqualByComparingTo("127.00");
        assertThatThrownBy(() -> fxConversionService.convert(new BigDecimal("100.00"), "GBP", "CHF", LocalDate.of(2026, 12, 1), 2))
                .isInstanceOf(MissingDataException.class);

        // 6. Dividend entitlement on exDate 2026-12-15 (position = 120 shares * 0.25 GBP = 30.00 GBP)
        var divAction = new CorporateAction("CA-BP-DIV", "INST-UK-BP", "DIVIDEND",
                LocalDate.of(2026, 12, 15), null, new BigDecimal("0.25"), "GBP", bt);
        var ent = dividendService.computeAndPost("ACC-UK-1", divAction, "ops_maker");
        assertThat(ent.getCashAmount()).isEqualByComparingTo("30.0000");
    }

    @Test
    void enforcesEncryptionMfaAndTenantIsolation() {
        var unconfigured = new AesGcmEncryptionService("");
        assertThat(unconfigured.isConfigured()).isFalse();
        assertThatThrownBy(() -> unconfigured.encrypt("secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not configured");

        String keyB64 = Base64.getEncoder().encodeToString(new byte[32]);
        var configured = new AesGcmEncryptionService(keyB64);
        String enc = configured.encrypt("JBSWY3DPEHPK3PXP");
        assertThat(configured.decrypt(enc)).isEqualTo("JBSWY3DPEHPK3PXP");

        String secret = totpMfaService.generateSecretBase32();
        Instant now = Instant.now();
        int code = totpMfaService.generateCodeForStep(secret, now.getEpochSecond() / 30);
        assertThat(totpMfaService.verifyCode(secret, code, now)).isTrue();

        userManagementService.createUser("tenant2_user", "strong-pass-123", "TRADER", "TENANT-2", "admin1");
        tenantAccessService.assertCanAccessTenant("trader1", "TENANT-1");
        assertThatThrownBy(() -> tenantAccessService.assertCanAccessTenant("tenant2_user", "TENANT-1"))
                .isInstanceOf(AccessDeniedException.class);
    }
}
