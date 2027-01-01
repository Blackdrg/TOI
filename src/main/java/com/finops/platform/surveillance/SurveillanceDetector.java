package com.finops.platform.surveillance;

import com.finops.platform.ledger.Side;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Rule-based + statistical detectors for wash trades, spoofing, layering, front running,
 * marking the close, and unusual volume.
 */
@Component
public class SurveillanceDetector {

    private final StatisticalBaseline baseline;

    public SurveillanceDetector(StatisticalBaseline baseline) {
        this.baseline = baseline;
    }

    public List<DetectedAlert> evaluateOrderStream(
            List<OrderEvent> events,
            List<Double> historicalVolumes,
            LocalTime marketCloseUtc,
            double unusualVolumeZThreshold) {
        List<DetectedAlert> alerts = new ArrayList<>();
        List<OrderEvent> sorted = events.stream()
                .sorted(Comparator.comparing(OrderEvent::eventTime))
                .toList();

        detectWashTrades(sorted, alerts);
        detectSpoofing(sorted, alerts);
        detectLayering(sorted, alerts);
        detectFrontRunning(sorted, alerts);
        detectMarkingTheClose(sorted, marketCloseUtc, alerts);
        detectUnusualVolume(sorted, historicalVolumes, unusualVolumeZThreshold, alerts);

        return alerts;
    }

    private void detectWashTrades(List<OrderEvent> events, List<DetectedAlert> alerts) {
        List<OrderEvent> fills = events.stream().filter(e -> "FILL".equals(e.eventType())).toList();
        for (int i = 0; i < fills.size(); i++) {
            for (int j = i + 1; j < fills.size(); j++) {
                OrderEvent a = fills.get(i);
                OrderEvent b = fills.get(j);
                if (Duration.between(a.eventTime(), b.eventTime()).abs().getSeconds() <= 60
                        && a.accountId().equals(b.accountId())
                        && a.instrumentId().equals(b.instrumentId())
                        && a.side() != b.side()
                        && a.quantity().compareTo(b.quantity()) == 0
                        && a.price().compareTo(b.price()) == 0) {
                    alerts.add(new DetectedAlert(
                            SurveillanceRuleType.WASH_TRADE,
                            a.accountId(),
                            a.instrumentId(),
                            a.traderId(),
                            "HIGH",
                            "Opposite fills in same account within 60s: " + a.orderId() + " & " + b.orderId(),
                            List.of(a, b)));
                }
            }
        }
    }

    private void detectSpoofing(List<OrderEvent> events, List<DetectedAlert> alerts) {
        for (int i = 0; i < events.size(); i++) {
            OrderEvent cancel = events.get(i);
            if (!"CANCEL".equals(cancel.eventType())) {
                continue;
            }
            // Look for matching NEW order cancelled within 5s, followed by opposite-side FILL within 10s
            boolean quickCancel = events.stream().anyMatch(e ->
                    "NEW".equals(e.eventType())
                            && e.orderId().equals(cancel.orderId())
                            && Duration.between(e.eventTime(), cancel.eventTime()).toMillis() <= 5000);
            if (!quickCancel) {
                continue;
            }
            OrderEvent oppositeFill = events.stream()
                    .filter(e -> "FILL".equals(e.eventType())
                            && e.accountId().equals(cancel.accountId())
                            && e.instrumentId().equals(cancel.instrumentId())
                            && e.side() != cancel.side()
                            && !e.eventTime().isBefore(cancel.eventTime())
                            && Duration.between(cancel.eventTime(), e.eventTime()).getSeconds() <= 10)
                    .findFirst()
                    .orElse(null);
            if (oppositeFill != null) {
                alerts.add(new DetectedAlert(
                        SurveillanceRuleType.SPOOFING,
                        cancel.accountId(),
                        cancel.instrumentId(),
                        cancel.traderId(),
                        "HIGH",
                        "Quick cancel of " + cancel.orderId() + " followed by opposite fill " + oppositeFill.orderId(),
                        List.of(cancel, oppositeFill)));
            }
        }
    }

    private void detectLayering(List<OrderEvent> events, List<DetectedAlert> alerts) {
        var cancelsByAcctInst = events.stream()
                .filter(e -> "CANCEL".equals(e.eventType()))
                .collect(Collectors.groupingBy(e -> e.accountId() + "|" + e.instrumentId() + "|" + e.side()));
        for (var entry : cancelsByAcctInst.entrySet()) {
            List<OrderEvent> cancels = entry.getValue();
            Set<BigDecimal> distinctPrices = cancels.stream().map(OrderEvent::price).collect(Collectors.toSet());
            if (cancels.size() >= 3 && distinctPrices.size() >= 3) {
                OrderEvent sample = cancels.getFirst();
                alerts.add(new DetectedAlert(
                        SurveillanceRuleType.LAYERING,
                        sample.accountId(),
                        sample.instrumentId(),
                        sample.traderId(),
                        "HIGH",
                        cancels.size() + " cancelled orders across " + distinctPrices.size() + " price levels",
                        cancels));
            }
        }
    }

    private void detectFrontRunning(List<OrderEvent> events, List<DetectedAlert> alerts) {
        List<OrderEvent> clientOrders = events.stream().filter(OrderEvent::isClientOrder).toList();
        List<OrderEvent> propFills = events.stream()
                .filter(e -> !e.isClientOrder() && "FILL".equals(e.eventType()))
                .toList();
        for (OrderEvent prop : propFills) {
            for (OrderEvent client : clientOrders) {
                if (prop.instrumentId().equals(client.instrumentId())
                        && prop.side() == client.side()
                        && !prop.eventTime().isAfter(client.eventTime())
                        && Duration.between(prop.eventTime(), client.eventTime()).getSeconds() <= 30) {
                    alerts.add(new DetectedAlert(
                            SurveillanceRuleType.FRONT_RUNNING,
                            prop.accountId(),
                            prop.instrumentId(),
                            prop.traderId(),
                            "CRITICAL",
                            "Prop fill " + prop.orderId() + " preceded client order " + client.orderId(),
                            List.of(prop, client)));
                }
            }
        }
    }

    private void detectMarkingTheClose(List<OrderEvent> events, LocalTime marketCloseUtc, List<DetectedAlert> alerts) {
        if (marketCloseUtc == null) {
            return;
        }
        for (OrderEvent e : events) {
            if (!"FILL".equals(e.eventType())) {
                continue;
            }
            LocalTime t = e.eventTime().atZone(ZoneOffset.UTC).toLocalTime();
            long secsToClose = Duration.between(t, marketCloseUtc).getSeconds();
            if (secsToClose >= 0 && secsToClose <= 300) {
                alerts.add(new DetectedAlert(
                        SurveillanceRuleType.MARKING_THE_CLOSE,
                        e.accountId(),
                        e.instrumentId(),
                        e.traderId(),
                        "MEDIUM",
                        "Aggressive fill " + e.orderId() + " within " + secsToClose + "s of close",
                        List.of(e)));
            }
        }
    }

    private void detectUnusualVolume(
            List<OrderEvent> events, List<Double> historicalVolumes, double zThreshold, List<DetectedAlert> alerts) {
        if (historicalVolumes == null || historicalVolumes.size() < 3) {
            return;
        }
        var stats = baseline.compute(historicalVolumes);
        for (OrderEvent e : events) {
            if (!"FILL".equals(e.eventType())) {
                continue;
            }
            double z = baseline.zScore(e.quantity().doubleValue(), stats);
            if (z >= zThreshold) {
                alerts.add(new DetectedAlert(
                        SurveillanceRuleType.UNUSUAL_VOLUME,
                        e.accountId(),
                        e.instrumentId(),
                        e.traderId(),
                        "MEDIUM",
                        String.format("Fill %s qty=%.2f exceeds baseline (z=%.2f)", e.orderId(), e.quantity(), z),
                        List.of(e)));
            }
        }
    }

    public boolean detectInsiderDealing(boolean connectedAccount, Instant tradeTime, Instant announcementTime) {
        return connectedAccount && tradeTime != null && announcementTime != null
                && tradeTime.isBefore(announcementTime)
                && Duration.between(tradeTime, announcementTime).toHours() <= 24;
    }

    public boolean detectEtfDivergence(BigDecimal etfPrice, BigDecimal basketNav, BigDecimal thresholdPct) {
        if (etfPrice == null || basketNav == null || basketNav.compareTo(BigDecimal.ZERO) <= 0) return false;
        BigDecimal diffPct = etfPrice.subtract(basketNav).abs()
                .divide(basketNav, 6, java.math.RoundingMode.HALF_UP);
        return diffPct.compareTo(thresholdPct) > 0;
    }

    public boolean detectRumourBased(BigDecimal volumeRatio, boolean unconfirmedNews, boolean priceReversal) {
        return unconfirmedNews && priceReversal && volumeRatio != null
                && volumeRatio.compareTo(new BigDecimal("2.0")) > 0;
    }

    public boolean detectCrossAsset(boolean hasPositionInA, BigDecimal priceMoveB, BigDecimal thresholdPct) {
        return hasPositionInA && priceMoveB != null && priceMoveB.abs().compareTo(thresholdPct) > 0;
    }

    public boolean detectPriceSpikeGap(BigDecimal priceMovePct, BigDecimal volatilityBandPct, boolean linkedToAccount) {
        return linkedToAccount && priceMovePct != null && volatilityBandPct != null
                && priceMovePct.abs().compareTo(volatilityBandPct) > 0;
    }

    public boolean detectOffMarketPrice(BigDecimal tradePrice, BigDecimal bid, BigDecimal ask, BigDecimal tolerancePct) {
        if (tradePrice == null || bid == null || ask == null) return false;
        BigDecimal lower = bid.multiply(BigDecimal.ONE.subtract(tolerancePct));
        BigDecimal upper = ask.multiply(BigDecimal.ONE.add(tolerancePct));
        return tradePrice.compareTo(lower) < 0 || tradePrice.compareTo(upper) > 0;
    }

    public boolean detectConcentration(BigDecimal accountSharePct, BigDecimal limitPct) {
        return accountSharePct != null && limitPct != null && accountSharePct.compareTo(limitPct) > 0;
    }

    public boolean detectMomentumIgnition(int aggressiveOrders, boolean othersFollow, boolean quickReversal) {
        return aggressiveOrders >= 5 && othersFollow && quickReversal;
    }

    public record OrderEvent(
            String orderId,
            String accountId,
            String instrumentId,
            String traderId,
            Side side,
            BigDecimal quantity,
            BigDecimal price,
            String eventType,
            boolean isClientOrder,
            Instant eventTime) {
    }

    public record DetectedAlert(
            SurveillanceRuleType alertType,
            String accountId,
            String instrumentId,
            String traderId,
            String severity,
            String evidenceSummary,
            List<OrderEvent> replayEvents) {
    }
}
