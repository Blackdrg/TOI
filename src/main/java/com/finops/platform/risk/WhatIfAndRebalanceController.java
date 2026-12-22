package com.finops.platform.risk;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/risk")
public class WhatIfAndRebalanceController {

    @PostMapping("/what-if")
    @PreAuthorize("hasAnyRole('TRADER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public Map<String, Object> runWhatIf(@Valid @RequestBody WhatIfRequest req) {
        double eqShock = req.equityShockPct() / 100.0;
        double volShock = req.volShockPct() / 100.0;
        double stressedPnl = req.marketValue() * req.beta() * eqShock;
        double stressedVar99 = req.baseVar99() * (1.0 + Math.abs(eqShock) + volShock * 0.5);
        return Map.of(
                "symbol", req.symbol(),
                "stressedPnl", BigDecimal.valueOf(stressedPnl).setScale(2, RoundingMode.HALF_EVEN),
                "stressedVar99", BigDecimal.valueOf(stressedVar99).setScale(2, RoundingMode.HALF_EVEN),
                "breached", stressedVar99 > req.maxVar99Limit()
        );
    }

    @PostMapping("/rebalance")
    @PreAuthorize("hasAnyRole('TRADER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public Map<String, Object> rebalance(@Valid @RequestBody RebalanceRequest req) {
        double totalValue = req.positions().stream().mapToDouble(RebalancePosition::marketValue).sum();
        List<Map<String, Object>> trades = req.positions().stream().map(p -> {
            double targetValue = totalValue * p.targetWeight();
            double delta = targetValue - p.marketValue();
            return Map.<String, Object>of(
                    "symbol", p.symbol(),
                    "deltaValue", BigDecimal.valueOf(delta).setScale(2, RoundingMode.HALF_EVEN),
                    "action", delta >= 0 ? "BUY" : "SELL"
            );
        }).toList();
        return Map.of("totalValue", BigDecimal.valueOf(totalValue).setScale(2, RoundingMode.HALF_EVEN), "trades", trades);
    }

    public record WhatIfRequest(
            @NotNull String symbol,
            double marketValue,
            double beta,
            double baseVar99,
            double equityShockPct,
            double volShockPct,
            double maxVar99Limit) {
    }

    public record RebalancePosition(@NotNull String symbol, double marketValue, double targetWeight) {
    }

    public record RebalanceRequest(@NotNull List<RebalancePosition> positions) {
    }
}
