package com.finops.platform.referencedata;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;

@RestController
@RequestMapping("/api/v1/referencedata/corporate-actions")
public class CorporateActionController {

    @PostMapping("/split")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public SplitResponse applySplit(@Valid @RequestBody SplitRequest request) {
        BigDecimal ratio = BigDecimal.valueOf(request.newShares()).divide(BigDecimal.valueOf(request.oldShares()), 8, RoundingMode.HALF_EVEN);
        BigDecimal adjustedQty = request.currentQuantity().multiply(ratio).setScale(4, RoundingMode.HALF_EVEN);
        BigDecimal adjustedPrice = request.currentPrice().divide(ratio, 4, RoundingMode.HALF_EVEN);
        return new SplitResponse(request.symbol(), request.oldShares() + ":" + request.newShares(), adjustedQty, adjustedPrice);
    }

    public record SplitRequest(@NotBlank String symbol, @Positive int oldShares, @Positive int newShares, BigDecimal currentQuantity, BigDecimal currentPrice) {}
    public record SplitResponse(String symbol, String ratio, BigDecimal adjustedQuantity, BigDecimal adjustedPrice) {}
}
