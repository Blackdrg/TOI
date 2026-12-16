package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.dataquality.MadOutlierDetector;
import com.finops.platform.execution.ExecutionAlgorithmEngine;
import com.finops.platform.execution.MarketImpactModel;
import com.finops.platform.execution.OrderExecutionService;
import com.finops.platform.ledger.CostBasisAndPnlService;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.Trade;
import com.finops.platform.risk.OptionPricingModel;
import com.finops.platform.risk.VarBacktester;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

/**
 * Exports actual Java model outputs to research/java_verification_snapshot.json
 * so independent_recalculation.py compares against real Java results.
 */
class JavaOutputSnapshotExporterTest {

    @Test
    void exportsActualJavaOutputsForPythonCrossCheck() throws Exception {
        Instant now = Instant.parse("2026-12-16T12:00:00Z");
        BitemporalTimestamp bt = new BitemporalTimestamp(now, now);

        var pnl = new CostBasisAndPnlService().calculateFifo(List.of(
                new Trade("T1", "A", "I", "C", Side.BUY, new BigDecimal("100"), new BigDecimal("10.00"),
                        new BigDecimal("1000.00"), "USD", LocalDate.now(), LocalDate.now(), "OMS", "V1", null, bt),
                new Trade("T2", "A", "I", "C", Side.SELL, new BigDecimal("40"), new BigDecimal("12.00"),
                        new BigDecimal("480.00"), "USD", LocalDate.now(), LocalDate.now(), "OMS", "V1", null, bt)),
                new BigDecimal("13.00"));

        double madZ = MadOutlierDetector.computeZScore(150.0, List.of(100.0, 101.0, 100.5, 99.5, 100.0, 100.2));

        var opt = new OptionPricingModel();
        var bsCall = opt.blackScholes(OptionPricingModel.OptionType.CALL, 100.0, 100.0, 1.0, 0.05, 0.20);
        double iv = opt.impliedVolatility(OptionPricingModel.OptionType.CALL, bsCall.price(), 100.0, 100.0, 1.0, 0.05);

        double[] losses = new double[100];
        losses[50] = 120.0;
        var kupiec = new VarBacktester().backtest(losses, 100.0, 0.99);

        var acSlices = new ExecutionAlgorithmEngine().almgrenChrissSchedule(1000.0, 1.0, 2.0, 5);
        var impactModel = new MarketImpactModel();
        impactModel.fitFromFills(List.of(new MarketImpactModel.ImpactObservation(10_000, 1_000_000, 0.02, 0.0016)));
        double sqrtImpact = impactModel.estimateImpact(10_000, 1_000_000, 0.02);
        double shortfallBps = OrderExecutionService.computeImplementationShortfallBps(
                Side.BUY, new BigDecimal("100.00"), new BigDecimal("100.50"));

        Map<String, Object> snapshot = Map.ofEntries(
                Map.entry("fifoOpenQty", pnl.openQuantity().doubleValue()),
                Map.entry("fifoRealisedPnl", pnl.realisedPnl().doubleValue()),
                Map.entry("fifoUnrealisedPnl", pnl.unrealisedPnl().doubleValue()),
                Map.entry("madZScore", madZ),
                Map.entry("bsCallPrice", bsCall.price()),
                Map.entry("bsCallDelta", bsCall.delta()),
                Map.entry("impliedVol", iv),
                Map.entry("kupiecLrPof", kupiec.kupiecLrPof()),
                Map.entry("almgrenChrissSlices", acSlices),
                Map.entry("sqrtImpact", sqrtImpact),
                Map.entry("shortfallBps", shortfallBps)
        );

        Path out = Path.of("research", "java_verification_snapshot.json");
        Files.writeString(out, new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(snapshot));
        assertThat(Files.exists(out)).isTrue();
    }
}
