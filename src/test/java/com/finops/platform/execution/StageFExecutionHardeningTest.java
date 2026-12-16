package com.finops.platform.execution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finops.platform.TestUserBootstrap;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.TradeRepository;
import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.referencedata.Counterparty;
import com.finops.platform.referencedata.CounterpartyRepository;
import com.finops.platform.referencedata.Instrument;
import com.finops.platform.referencedata.InstrumentRepository;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class StageFExecutionHardeningTest {

    @Autowired
    private KillSwitchService killSwitchService;

    @Autowired
    private ExecutionSafetyStateRepository safetyStateRepository;

    @Autowired
    private OrderExecutionService executionService;

    @Autowired
    private LocalExchangeSimulator exchangeSimulator;

    @Autowired
    private LowLatencyOrderPipeline lowLatencyPipeline;

    @Autowired
    private TradeRepository tradeRepository;

    @Autowired
    private InstrumentRepository instrumentRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @AfterEach
    void cleanup() {
        killSwitchService.resetKillSwitch();
    }

    @Test
    void persistsKillSwitchPostsFillsToLedgerSupportsCancelReplaceAndSimulatesFixGapRecovery() {
        Instant ts = Instant.parse("2026-12-01T00:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(ts, ts);
        if (!instrumentRepository.existsById("INST-F1")) {
            instrumentRepository.save(new Instrument("INST-F1", "AMZN", "US0231351067", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        }
        if (!accountRepository.existsById("ACC-F1")) {
            accountRepository.save(new Account("ACC-F1", "Exec Hardening Book", "USD", "TENANT-1", bt));
        }
        if (!counterpartyRepository.existsById("NASDAQ")) {
            counterpartyRepository.save(new Counterparty("NASDAQ", "NASDAQ Exchange", "5493001KJTIIGC8Y1R00", bt));
        }

        // F1: Persisted kill switch survives reload
        killSwitchService.activateKillSwitch();
        assertThat(safetyStateRepository.findById(1).orElseThrow().isKillSwitchActive()).isTrue();
        killSwitchService.loadPersistedState();
        assertThat(killSwitchService.isOrderSubmissionAllowed()).isFalse();
        killSwitchService.resetKillSwitch();
        assertThat(safetyStateRepository.findById(1).orElseThrow().isKillSwitchActive()).isFalse();

        // F2 + F4: Submit order -> simulate partial fill via LocalExchangeSimulator -> verify Trade posted to ledger
        var order = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                "CLI-F1-001", "ACC-F1", "INST-F1", Side.BUY,
                new BigDecimal("100"), new BigDecimal("210.00"), new BigDecimal("209.00"),
                new BigDecimal("209.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        assertThat(order.getState()).isEqualTo(OrderState.OPEN);

        var execReport = exchangeSimulator.simulateFill(order.getOrderId(), "NASDAQ",
                new BigDecimal("40"), new BigDecimal("209.50"), "trader1");
        assertThat(execReport).isNotNull();
        assertThat(tradeRepository.findAll().stream()
                .anyMatch(t -> t.getAccountId().equals("ACC-F1") && t.getQuantity().compareTo(new BigDecimal("40")) == 0))
                .isTrue();

        // F3: Replace remaining qty to 80 @ 211.00, then cancel
        var replaced = executionService.replaceOrder(order.getOrderId(),
                new BigDecimal("80"), new BigDecimal("211.00"), new BigDecimal("210.00"), "trader1");
        assertThat(replaced.getQuantity()).isEqualByComparingTo("80");

        var cancelled = executionService.cancelOrder(order.getOrderId(), "End of day", "trader1");
        assertThat(cancelled.getState()).isEqualTo(OrderState.CANCELLED);

        // F4: FIX sequence gap detection and resend recovery
        assertThat(exchangeSimulator.processInboundSequence(1)).isTrue();
        assertThatThrownBy(() -> exchangeSimulator.processInboundSequence(3))
                .isInstanceOf(LocalExchangeSimulator.SequenceGapException.class);
        assertThat(exchangeSimulator.recoverResend(1, 1)).hasSize(1);

        // F5: Disruptor path enforces PreTradeControlService (price band) and rejects cleanly on full buffer
        var bandRejected = lowLatencyPipeline.tryPublishChecked(
                "CLI-DISR-BAD", new BigDecimal("10"), new BigDecimal("300.00"), new BigDecimal("100.00"), BigDecimal.ZERO);
        assertThat(bandRejected.accepted()).isFalse();
        assertThat(bandRejected.reason()).isEqualTo("PRICE_BAND_EXCEEDED");
    }
}
