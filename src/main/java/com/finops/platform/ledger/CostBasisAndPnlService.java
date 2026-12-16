package com.finops.platform.ledger;

import com.finops.platform.common.DecimalRules;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Computes FIFO cost basis, realised P&L, and unrealised P&L for an ordered sequence of trades.
 */
@Component
public class CostBasisAndPnlService {

    public PnlSummary calculateFifo(List<Trade> trades, BigDecimal markPrice) {
        DecimalRules.requirePresent(markPrice, "markPrice");
        Deque<Lot> openLots = new ArrayDeque<>();
        BigDecimal realisedPnl = BigDecimal.ZERO;

        for (Trade trade : trades) {
            if ("CANCELLED".equals(trade.getStatus())
                    || "AMENDED".equals(trade.getStatus())
                    || trade.getReversalOfTradeId() != null) {
                continue;
            }
            BigDecimal qty = trade.getQuantity();
            BigDecimal px = trade.getPrice();

            if (trade.getSide() == Side.BUY) {
                qty = closeShortLots(openLots, qty, px);
                if (qty.compareTo(BigDecimal.ZERO) > 0) {
                    openLots.addLast(new Lot(Side.BUY, qty, px));
                }
            } else {
                // Closing long lots in FIFO order
                while (qty.compareTo(BigDecimal.ZERO) > 0 && !openLots.isEmpty() && openLots.peekFirst().side == Side.BUY) {
                    Lot head = openLots.peekFirst();
                    BigDecimal matched = qty.min(head.qty);
                    realisedPnl = realisedPnl.add(
                            px.subtract(head.price, DecimalRules.CALC_CONTEXT).multiply(matched, DecimalRules.CALC_CONTEXT),
                            DecimalRules.CALC_CONTEXT);
                    head.qty = head.qty.subtract(matched);
                    qty = qty.subtract(matched);
                    if (head.qty.compareTo(BigDecimal.ZERO) == 0) {
                        openLots.removeFirst();
                    }
                }
                if (qty.compareTo(BigDecimal.ZERO) > 0) {
                    openLots.addLast(new Lot(Side.SELL, qty, px));
                }
            }
        }

        BigDecimal netQty = BigDecimal.ZERO;
        BigDecimal totalCost = BigDecimal.ZERO;
        BigDecimal unrealisedPnl = BigDecimal.ZERO;
        for (Lot lot : openLots) {
            if (lot.side == Side.BUY) {
                netQty = netQty.add(lot.qty);
                totalCost = totalCost.add(lot.qty.multiply(lot.price, DecimalRules.CALC_CONTEXT));
                unrealisedPnl = unrealisedPnl.add(
                        markPrice.subtract(lot.price, DecimalRules.CALC_CONTEXT).multiply(lot.qty, DecimalRules.CALC_CONTEXT));
            } else {
                netQty = netQty.subtract(lot.qty);
                totalCost = totalCost.add(lot.qty.multiply(lot.price, DecimalRules.CALC_CONTEXT));
                unrealisedPnl = unrealisedPnl.add(
                        lot.price.subtract(markPrice, DecimalRules.CALC_CONTEXT).multiply(lot.qty, DecimalRules.CALC_CONTEXT));
            }
        }

        BigDecimal avgCost = netQty.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO.setScale(DecimalRules.PRICE_SCALE, DecimalRules.DEFAULT_ROUNDING)
                : DecimalRules.scalePrice(
                        totalCost.divide(netQty.abs(), DecimalRules.CALC_CONTEXT), "averageCostBasis");

        return new PnlSummary(
                DecimalRules.scaleQuantity(netQty, "openQuantity"),
                avgCost,
                DecimalRules.scaleMoney(realisedPnl, DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "realisedPnl"),
                DecimalRules.scaleMoney(unrealisedPnl, DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "unrealisedPnl"));
    }

    private static BigDecimal closeShortLots(Deque<Lot> openLots, BigDecimal buyQty, BigDecimal buyPx) {
        BigDecimal remaining = buyQty;
        while (remaining.compareTo(BigDecimal.ZERO) > 0 && !openLots.isEmpty() && openLots.peekFirst().side == Side.SELL) {
            Lot head = openLots.peekFirst();
            BigDecimal matched = remaining.min(head.qty);
            head.qty = head.qty.subtract(matched);
            remaining = remaining.subtract(matched);
            if (head.qty.compareTo(BigDecimal.ZERO) == 0) {
                openLots.removeFirst();
            }
        }
        return remaining;
    }

    private static final class Lot {
        final Side side;
        BigDecimal qty;
        final BigDecimal price;

        Lot(Side side, BigDecimal qty, BigDecimal price) {
            this.side = side;
            this.qty = qty;
            this.price = price;
        }
    }

    public record PnlSummary(
            BigDecimal openQuantity,
            BigDecimal averageCostBasis,
            BigDecimal realisedPnl,
            BigDecimal unrealisedPnl) {
    }
}
