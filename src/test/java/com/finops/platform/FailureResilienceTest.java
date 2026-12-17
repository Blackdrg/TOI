package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.MissingDataException;
import com.finops.platform.dataquality.XmlPriceParser;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.execution.OrderState;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import com.finops.platform.risk.ExposureService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Failure & resilience tests covering malformed files, duplicate orders, and missing market data.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class FailureResilienceTest {

    @Autowired
    private OrderExecutionService executionService;

    @Autowired
    private ExposureService exposureService;

    @Autowired
    private TradeIngestionService tradeIngestionService;

    @Autowired
    private InstrumentRepository instrumentRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @Test
    void rejectsXxeAndMalformedXmlWithoutSilentFallback() {
        var parser = new XmlPriceParser();
        byte[] xxeAttempt = """
                <?xml version="1.0"?>
                <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
                <prices><tick><idType>ISIN</idType><identifier>&xxe;</identifier></tick></prices>
                """.getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> parser.parse(xxeAttempt))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsDuplicateClientOrderIdAndMissingMarkPrice() {
        Instant seedTs = Instant.parse("2026-12-01T00:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(seedTs, seedTs);
        if (!accountRepository.existsById("ACC-1")) {
            accountRepository.save(new Account("ACC-1", "Default Book", "USD", "TENANT-1", bt));
        }
        var cmd = new OrderExecutionService.SubmitOrderCommand(
                "DUP-RESIL-001", "ACC-1", "INST-AAPL", Side.BUY,
                new BigDecimal("10"), new BigDecimal("100"), new BigDecimal("100"),
                new BigDecimal("100"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ");

        var first = executionService.submitOrder(cmd, "trader1");
        assertThat(first.getState()).isEqualTo(OrderState.OPEN);

        var duplicate = executionService.submitOrder(cmd, "trader1");
        assertThat(duplicate.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(duplicate.getRejectReason()).isEqualTo("DUPLICATE_CLIENT_ORDER_ID");

        // Seed self-contained trade so missing mark price for INST-RESIL must throw MissingDataException
        instrumentRepository.save(new Instrument("INST-RESIL", "RSL", "US0000000001", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        accountRepository.save(new Account("ACC-RESIL", "Resilience Book", "USD", "TENANT-1", bt));
        counterpartyRepository.save(new Counterparty("CP-RESIL", "Broker R", "5493001KJTIIGC8Y1R99", bt));
        tradeIngestionService.recordTrade(new TradeIngestionService.RecordTradeCommand(
                "TRD-RESIL-1", "ACC-RESIL", "INST-RESIL", "CP-RESIL", Side.BUY,
                new BigDecimal("10"), new BigDecimal("50"), seedTs, "TEST", null), "trader1");

        assertThatThrownBy(() -> exposureService.evaluateAccount("ACC-RESIL", Instant.now(), Map.of()))
                .isInstanceOf(MissingDataException.class);
    }
}
