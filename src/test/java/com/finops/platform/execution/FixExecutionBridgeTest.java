package com.finops.platform.execution;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.TestUserBootstrap;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.connectors.FixOrderGateway;
import com.finops.platform.ledger.LedgerReplayService;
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
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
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
import quickfix.field.Text;
import quickfix.fix44.ExecutionReport;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class FixExecutionBridgeTest {

    @Autowired private FixOrderGateway fixOrderGateway;
    @Autowired private FixExecutionBridgeService bridgeService;
    @Autowired private OrderExecutionService executionService;
    @Autowired private ExecutionOrderRepository orderRepository;
    @Autowired private TradeRepository tradeRepository;
    @Autowired private LedgerReplayService ledgerReplayService;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private CounterpartyRepository counterpartyRepository;

    @Test
    void wiresFixExecutionReportsToOrderStateAndLedgerHandlingPartialFillsDuplicatesRejectsAndReconnects() throws Exception {
        Instant t0 = Instant.parse("2026-12-17T10:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(t0, t0);
        if (!instrumentRepository.existsById("INST-FIXB")) {
            instrumentRepository.save(new Instrument("INST-FIXB", "FIXB", "US00000FIXB1", "CASH_EQUITY", "USD", "US_CASH_EQUITY", bt));
        }
        String acctId = "ACC-FIXB-" + UUID.randomUUID().toString().substring(0, 8);
        accountRepository.save(new Account(acctId, "FIX Bridge Book", "USD", "TENANT-1", bt));
        if (!counterpartyRepository.existsById("NASDAQ")) {
            counterpartyRepository.save(new Counterparty("NASDAQ", "NASDAQ Venue", "5493001KJTIIGC8Y1R00", bt));
        }

        SessionID sessionId = new SessionID("FIX.4.4", "FINOPS", "NASDAQ");

        // 1. Session logon -> logout -> logon (reconnect)
        fixOrderGateway.onLogon(sessionId);
        assertThat(bridgeService.isSessionActive(sessionId.toString())).isTrue();
        fixOrderGateway.onLogout(sessionId);
        assertThat(bridgeService.isSessionActive(sessionId.toString())).isFalse();
        fixOrderGateway.onLogon(sessionId);
        assertThat(bridgeService.isSessionActive(sessionId.toString())).isTrue();
        assertThat(bridgeService.getReconnectCount()).isGreaterThanOrEqualTo(1);

        // 2. Partial fill -> OrderState.PARTIALLY_FILLED + ledger trade booked
        String clOrdId1 = "CL-FIXB-1-" + UUID.randomUUID().toString().substring(0, 6);
        var order1 = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                clOrdId1, acctId, "INST-FIXB", Side.BUY,
                new BigDecimal("100"), new BigDecimal("150.00"), new BigDecimal("150.00"),
                new BigDecimal("150.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");

        ExecutionReport partial = new ExecutionReport(
                new OrderID(order1.getOrderId()),
                new ExecID("EXEC-PART-1-" + clOrdId1),
                new ExecType(ExecType.PARTIAL_FILL),
                new OrdStatus(OrdStatus.PARTIALLY_FILLED),
                new quickfix.field.Side(quickfix.field.Side.BUY),
                new LeavesQty(60.0),
                new CumQty(40.0),
                new AvgPx(150.0));
        partial.set(new ClOrdID(clOrdId1));
        partial.set(new LastQty(40.0));
        partial.set(new LastPx(150.0));
        fixOrderGateway.fromApp(partial, sessionId);

        var afterPartial = orderRepository.findById(order1.getOrderId()).orElseThrow();
        assertThat(afterPartial.getState()).isEqualTo(OrderState.PARTIALLY_FILLED);
        assertThat(afterPartial.getFilledQuantity()).isEqualByComparingTo("40");

        // 3. Duplicate ExecID -> ignored without double-filling or double-booking ledger
        fixOrderGateway.fromApp(partial, sessionId);
        var afterDup = orderRepository.findById(order1.getOrderId()).orElseThrow();
        assertThat(afterDup.getFilledQuantity()).isEqualByComparingTo("40");

        // 4. Final fill -> OrderState.FILLED + ledger position = 100
        ExecutionReport finalFill = new ExecutionReport(
                new OrderID(order1.getOrderId()),
                new ExecID("EXEC-FULL-2-" + clOrdId1),
                new ExecType(ExecType.FILL),
                new OrdStatus(OrdStatus.FILLED),
                new quickfix.field.Side(quickfix.field.Side.BUY),
                new LeavesQty(0.0),
                new CumQty(100.0),
                new AvgPx(150.0));
        finalFill.set(new ClOrdID(clOrdId1));
        finalFill.set(new LastQty(60.0));
        finalFill.set(new LastPx(150.0));
        fixOrderGateway.fromApp(finalFill, sessionId);

        var afterFull = orderRepository.findById(order1.getOrderId()).orElseThrow();
        assertThat(afterFull.getState()).isEqualTo(OrderState.FILLED);
        assertThat(afterFull.getFilledQuantity()).isEqualByComparingTo("100");
        var positions = ledgerReplayService.replayAccountPositions(acctId, Instant.now(), Instant.now());
        assertThat(positions).hasSize(1);
        assertThat(positions.getFirst().netQuantity()).isEqualByComparingTo("100");
        assertThat(tradeRepository.findForAccountBitemporalReplay(acctId, Instant.now(), Instant.now())).hasSize(2);

        // 5. Venue reject -> OrderState.REJECTED
        String clOrdId2 = "CL-FIXB-2-" + UUID.randomUUID().toString().substring(0, 6);
        var order2 = executionService.submitOrder(new OrderExecutionService.SubmitOrderCommand(
                clOrdId2, acctId, "INST-FIXB", Side.BUY,
                new BigDecimal("10"), new BigDecimal("150.00"), new BigDecimal("150.00"),
                new BigDecimal("150.00"), BigDecimal.ZERO, ExecutionStrategy.DIRECT, "NASDAQ"), "trader1");
        ExecutionReport reject = new ExecutionReport(
                new OrderID(order2.getOrderId()),
                new ExecID("EXEC-REJ-" + clOrdId2),
                new ExecType(ExecType.REJECTED),
                new OrdStatus(OrdStatus.REJECTED),
                new quickfix.field.Side(quickfix.field.Side.BUY),
                new LeavesQty(0.0),
                new CumQty(0.0),
                new AvgPx(0.0));
        reject.set(new ClOrdID(clOrdId2));
        reject.set(new Text("PRICE_OUT_OF_BAND"));
        fixOrderGateway.fromApp(reject, sessionId);

        var afterReject = orderRepository.findById(order2.getOrderId()).orElseThrow();
        assertThat(afterReject.getState()).isEqualTo(OrderState.REJECTED);
        assertThat(afterReject.getRejectReason()).isEqualTo("PRICE_OUT_OF_BAND");
    }
}
