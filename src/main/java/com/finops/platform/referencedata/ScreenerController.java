package com.finops.platform.referencedata;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/referencedata/screener")
public class ScreenerController {

    private static final List<ScreenerInstrument> UNIVERSE = List.of(
            new ScreenerInstrument("NVDA", "NASDAQ", "US", "EQUITY", 138.42, 1.42, 42.5),
            new ScreenerInstrument("AAPL", "NASDAQ", "US", "EQUITY", 228.10, 1.15, 31.2),
            new ScreenerInstrument("MSFT", "NASDAQ", "US", "EQUITY", 415.80, 1.05, 34.8),
            new ScreenerInstrument("RELIANCE.NS", "NSE", "IN", "EQUITY", 2950.00, 0.98, 26.4),
            new ScreenerInstrument("HSBA.L", "LSE", "UK", "EQUITY", 720.50, 0.85, 9.8),
            new ScreenerInstrument("SAP.DE", "XETRA", "EU", "EQUITY", 218.40, 1.08, 29.1)
    );

    @GetMapping
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<ScreenerInstrument> screen(
            @RequestParam(required = false) String market,
            @RequestParam(required = false) Double maxPe,
            @RequestParam(required = false) Double minBeta) {
        return UNIVERSE.stream()
                .filter(i -> market == null || market.isBlank() || i.market().equalsIgnoreCase(market))
                .filter(i -> maxPe == null || i.peRatio() <= maxPe)
                .filter(i -> minBeta == null || i.beta() >= minBeta)
                .toList();
    }

    public record ScreenerInstrument(
            String symbol,
            String exchange,
            String market,
            String assetClass,
            double lastPrice,
            double beta,
            double peRatio) {
    }
}
