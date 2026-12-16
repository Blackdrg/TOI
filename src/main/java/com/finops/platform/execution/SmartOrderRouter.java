package com.finops.platform.execution;

import com.finops.platform.ledger.Side;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Smart order router used only when multiple execution venues are available.
 */
@Component
public class SmartOrderRouter {

    public VenueQuote selectBestVenue(Side side, BigDecimal requiredQty, List<VenueQuote> quotes) {
        if (quotes == null || quotes.isEmpty()) {
            throw new IllegalArgumentException("At least one venue quote is required");
        }
        if (quotes.size() == 1) {
            return quotes.getFirst();
        }
        List<VenueQuote> eligible = quotes.stream()
                .filter(q -> q.availableQty().compareTo(requiredQty) >= 0)
                .toList();
        List<VenueQuote> pool = eligible.isEmpty() ? quotes : eligible;

        return side == Side.BUY
                ? pool.stream().min(Comparator.comparing(q -> q.price().add(q.feePerShare()))).orElseThrow()
                : pool.stream().max(Comparator.comparing(q -> q.price().subtract(q.feePerShare()))).orElseThrow();
    }

    public record VenueQuote(String venue, BigDecimal price, BigDecimal availableQty, BigDecimal feePerShare) {
    }
}
