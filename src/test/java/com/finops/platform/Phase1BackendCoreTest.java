package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.chat.IbChatChannel;
import com.finops.platform.chat.IbChatMessage;
import com.finops.platform.chat.IbChatService;
import com.finops.platform.common.PageResult;
import com.finops.platform.execution.DemoExecutionVenueService;
import com.finops.platform.execution.ExecutionOrder;
import com.finops.platform.execution.ExecutionOrderRepository;
import com.finops.platform.execution.ExecutionStrategy;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.ledger.Side;
import com.finops.platform.reconciliation.ThreeFileReconciliationService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import quickfix.fix44.ExecutionReport;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Phase1BackendCoreTest {

    @Autowired
    private DemoExecutionVenueService demoVenueService;

    @Autowired
    private OrderExecutionService orderExecutionService;

    @Autowired
    private ExecutionOrderRepository orderRepository;

    @Autowired
    private ThreeFileReconciliationService threeFileService;

    @Autowired
    private IbChatService ibChatService;

    @Autowired
    private AuditLogService auditLogService;

    @Test
    void demoVenueAutoFillsGenerateDeterministicPartialAndFullFills() {
        List<BigDecimal> slices = demoVenueService.computeDeterministicSlices("ORD-DEMO-001", new BigDecimal("250"));
        assertThat(slices).hasSizeBetween(2, 3);
        BigDecimal total = slices.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(total).isEqualByComparingTo("250.00000000");

        BigDecimal buyPx = demoVenueService.computeDeterministicFillPrice(
                "ORD-DEMO-001", Side.BUY, new BigDecimal("180.00"), 0);
        BigDecimal sellPx = demoVenueService.computeDeterministicFillPrice(
                "ORD-DEMO-001", Side.SELL, new BigDecimal("180.00"), 0);
        assertThat(buyPx).isGreaterThan(new BigDecimal("180.00"));
        assertThat(sellPx).isLessThan(new BigDecimal("180.00"));
    }

    @Test
    void threeFileReconciliationDetectsMatchesAndBreaks() {
        String header = "tradeRef,accountId,instrumentId,side,quantity,price,currency\n";
        String internalCsv = header
                + "TRD-1,ACC-1,AAPL,BUY,100,180.00,USD\n"
                + "TRD-2,ACC-1,MSFT,SELL,50,400.00,USD\n"
                + "TRD-3,ACC-1,GOOG,BUY,25,150.00,USD\n";
        String custodianCsv = header
                + "TRD-1,ACC-1,AAPL,BUY,100,180.005,USD\n"
                + "TRD-2,ACC-1,MSFT,SELL,45,400.00,USD\n";
        String clearingCsv = header
                + "TRD-1,ACC-1,AAPL,BUY,100,180.00,USD\n"
                + "TRD-2,ACC-1,MSFT,SELL,50,400.00,USD\n"
                + "TRD-3,ACC-1,GOOG,BUY,25,150.00,USD\n";

        var result = threeFileService.importAndReconcile(
                new MockMultipartFile("internalLedgerFile", "internal.csv", "text/csv", internalCsv.getBytes(StandardCharsets.UTF_8)),
                new MockMultipartFile("custodianFile", "custodian.csv", "text/csv", custodianCsv.getBytes(StandardCharsets.UTF_8)),
                new MockMultipartFile("clearingFile", "clearing.csv", "text/csv", clearingCsv.getBytes(StandardCharsets.UTF_8)),
                BigDecimal.ZERO,
                new BigDecimal("0.01"),
                "ops_maker");

        assertThat(result.totalRecords()).isEqualTo(3);
        assertThat(result.matchedCount()).isEqualTo(1);
        assertThat(result.breakCount()).isEqualTo(2);
    }

    @Test
    void pageResultPaginatesCorrectly() {
        List<String> items = List.of("a", "b", "c", "d", "e");
        PageResult<String> page0 = PageResult.paginate(items, PageRequest.of(0, 2));
        assertThat(page0.content()).containsExactly("a", "b");
        assertThat(page0.totalElements()).isEqualTo(5);
        assertThat(page0.totalPages()).isEqualTo(3);
        assertThat(page0.first()).isTrue();
        assertThat(page0.last()).isFalse();

        PageResult<String> page2 = PageResult.paginate(items, PageRequest.of(2, 2));
        assertThat(page2.content()).containsExactly("e");
        assertThat(page2.last()).isTrue();
    }

    @Test
    void persistentIbChatEnforcesTenantIsolationAndPersistsMessages() {
        IbChatChannel channel = ibChatService.createChannel("TENANT-A", "Equities Desk", "DESK", "alice");
        IbChatMessage msg = ibChatService.sendMessage("TENANT-A", channel.getChannelId(), "alice", "Buying 1k AAPL", "AAPL");
        assertThat(msg.getMessageId()).startsWith("MSG-");

        PageResult<IbChatMessage> history = ibChatService.getMessages("TENANT-A", channel.getChannelId(), PageRequest.of(0, 10));
        assertThat(history.content()).hasSize(1);
        assertThat(history.content().get(0).getTickerTag()).isEqualTo("AAPL");

        assertThatThrownBy(() -> ibChatService.getMessages("TENANT-B", channel.getChannelId(), PageRequest.of(0, 10)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
