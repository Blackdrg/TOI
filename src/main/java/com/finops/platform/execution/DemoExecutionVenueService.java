package com.finops.platform.execution;

import com.finops.platform.common.DecimalRules;
import com.finops.platform.ledger.Side;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import quickfix.fix44.ExecutionReport;

/**
 * Deterministic demo execution venue simulator engine (WP-07).
 *
 * <p>Processes incoming orders, simulates realistic order book liquidity and slippage using
 * strict {@link BigDecimal} arithmetic, generates partial and full fills, and publishes
 * execution reports to the ledger and blotter via {@link LocalExchangeSimulator}.
 */
@Service
public class DemoExecutionVenueService {

    private static final BigDecimal BPS_DIVISOR = new BigDecimal("10000");
    private static final BigDecimal PARTIAL_SLICE_THRESHOLD = new BigDecimal("100");
    private static final BigDecimal DEFAULT_REFERENCE_PRICE = new BigDecimal("100.00000000");
    private static final String DEFAULT_DEMO_VENUE = "DEMO_VENUE";

    private final ExecutionOrderRepository orderRepository;
    private final LocalExchangeSimulator exchangeSimulator;
    private final boolean autoFillOnSubmit;

    public DemoExecutionVenueService(
            ExecutionOrderRepository orderRepository,
            LocalExchangeSimulator exchangeSimulator,
            @Value("${finops.execution.demo-venue.auto-fill-on-submit:false}") boolean autoFillOnSubmit) {
        this.orderRepository = orderRepository;
        this.exchangeSimulator = exchangeSimulator;
        this.autoFillOnSubmit = autoFillOnSubmit;
    }

    public boolean isAutoFillOnSubmit() {
        return autoFillOnSubmit;
    }

    /**
     * Simulates deterministic partial/full fills for an open order and returns the generated
     * FIX {@link ExecutionReport}s.
     */
    @Transactional
    public List<ExecutionReport> processOrderAutoFills(String orderId, String actor) {
        ExecutionOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        if (order.getState() == OrderState.FILLED
                || order.getState() == OrderState.CANCELLED
                || order.getState() == OrderState.REJECTED) {
            return List.of();
        }

        BigDecimal remaining = order.getQuantity().subtract(order.getFilledQuantity());
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            return List.of();
        }

        String venue = (order.getTargetVenue() != null && !order.getTargetVenue().isBlank())
                ? order.getTargetVenue()
                : DEFAULT_DEMO_VENUE;
        BigDecimal basePrice = resolveBasePrice(order);
        List<BigDecimal> slices = computeDeterministicSlices(order.getOrderId(), remaining);
        List<ExecutionReport> reports = new ArrayList<>(slices.size());

        for (int i = 0; i < slices.size(); i++) {
            BigDecimal sliceQty = slices.get(i);
            BigDecimal fillPrice = computeDeterministicFillPrice(
                    order.getOrderId(), order.getSide(), basePrice, i);
            ExecutionReport report = exchangeSimulator.simulateFill(
                    orderId, venue, sliceQty, fillPrice, actor);
            reports.add(report);
        }

        return reports;
    }

    /**
     * Computes deterministic fill slices using BigDecimal arithmetic. Orders above the slice
     * threshold are split into 2 or 3 partial fills that sum exactly to {@code remaining}.
     */
    public List<BigDecimal> computeDeterministicSlices(String orderId, BigDecimal remaining) {
        if (remaining.compareTo(PARTIAL_SLICE_THRESHOLD) <= 0) {
            return List.of(DecimalRules.scaleQuantity(remaining, "remaining"));
        }

        int hash = Math.abs(Objects.hashCode(orderId));
        int sliceCount = (hash % 2 == 0) ? 2 : 3;
        List<BigDecimal> slices = new ArrayList<>(sliceCount);
        BigDecimal allocated = BigDecimal.ZERO;

        for (int i = 0; i < sliceCount - 1; i++) {
            BigDecimal ratio = sliceCount == 2
                    ? new BigDecimal("0.40")
                    : (i == 0 ? new BigDecimal("0.30") : new BigDecimal("0.35"));
            BigDecimal slice = remaining.multiply(ratio, DecimalRules.CALC_CONTEXT)
                    .setScale(DecimalRules.QUANTITY_SCALE, RoundingMode.DOWN);
            if (slice.compareTo(BigDecimal.ZERO) > 0) {
                slices.add(slice);
                allocated = allocated.add(slice);
            }
        }

        BigDecimal finalSlice = DecimalRules.scaleQuantity(remaining.subtract(allocated), "finalSlice");
        if (finalSlice.compareTo(BigDecimal.ZERO) > 0) {
            slices.add(finalSlice);
        }
        return slices;
    }

    /**
     * Computes a deterministic fill price with realistic spread/slippage (1-5 bps) in BigDecimal.
     */
    public BigDecimal computeDeterministicFillPrice(String orderId, Side side, BigDecimal basePrice, int sliceIndex) {
        byte[] bytes = (orderId + ":" + sliceIndex).getBytes(StandardCharsets.UTF_8);
        int sum = 0;
        for (byte b : bytes) {
            sum += (b & 0xFF);
        }
        int slippageBps = 1 + (sum % 5); // 1 to 5 bps deterministic slippage
        BigDecimal slippageFraction = new BigDecimal(slippageBps)
                .divide(BPS_DIVISOR, DecimalRules.CALC_CONTEXT);
        BigDecimal adjustment = basePrice.multiply(slippageFraction, DecimalRules.CALC_CONTEXT);

        BigDecimal rawPrice = side == Side.BUY
                ? basePrice.add(adjustment)
                : basePrice.subtract(adjustment);
        return DecimalRules.scalePrice(rawPrice.max(new BigDecimal("0.00000001")), "fillPrice");
    }

    private BigDecimal resolveBasePrice(ExecutionOrder order) {
        if (order.getLimitPrice() != null && order.getLimitPrice().compareTo(BigDecimal.ZERO) > 0) {
            return order.getLimitPrice();
        }
        if (order.getDecisionPrice() != null && order.getDecisionPrice().compareTo(BigDecimal.ZERO) > 0) {
            return order.getDecisionPrice();
        }
        return DEFAULT_REFERENCE_PRICE;
    }
}
