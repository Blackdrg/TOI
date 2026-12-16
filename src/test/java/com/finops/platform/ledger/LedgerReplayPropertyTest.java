package com.finops.platform.ledger;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.common.BitemporalTimestamp;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.BigRange;
import net.jqwik.api.constraints.Size;

class LedgerReplayPropertyTest {

    @Property
    void positionAlwaysEqualsSumOfSignedTrades(
            @ForAll @Size(min = 1, max = 50) List<@BigRange(min = "1", max = "10000") BigDecimal> quantities,
            @ForAll @Size(min = 1, max = 50) List<Side> sides) {

        Instant now = Instant.parse("2026-12-16T10:00:00Z");
        int count = Math.min(quantities.size(), sides.size());
        BigDecimal expectedNet = BigDecimal.ZERO;

        var trades = new java.util.ArrayList<Trade>(count);
        for (int i = 0; i < count; i++) {
            BigDecimal qty = quantities.get(i);
            Side side = sides.get(i);
            expectedNet = side == Side.BUY ? expectedNet.add(qty) : expectedNet.subtract(qty);
            trades.add(new Trade(
                    "T-" + i,
                    "ACC-1",
                    "AAPL",
                    "CP-1",
                    side,
                    qty,
                    new BigDecimal("100.00"),
                    qty.multiply(new BigDecimal("100.00")),
                    "USD",
                    LocalDate.of(2026, 12, 16),
                    LocalDate.of(2026, 12, 17),
                    "TEST",
                    "CASH_EQUITY_V1",
                    null,
                    new BitemporalTimestamp(now, now)));
        }

        List<PositionView> positions = LedgerReplayService.aggregate(trades, now, now);
        assertThat(positions).hasSize(1);
        assertThat(positions.getFirst().netQuantity()).isEqualByComparingTo(expectedNet);
        assertThat(positions.getFirst().tradeCount()).isEqualTo(count);
    }
}
