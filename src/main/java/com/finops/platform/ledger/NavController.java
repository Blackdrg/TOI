package com.finops.platform.ledger;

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
@RequestMapping("/api/v1/ledger/nav")
public class NavController {

    @PostMapping
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public NavResponse calculateNav(@Valid @RequestBody NavRequest request) {
        BigDecimal mgmtFee = request.grossAssetValue()
                .multiply(BigDecimal.valueOf(request.managementFeeBps()))
                .divide(BigDecimal.valueOf(10_000), 2, RoundingMode.HALF_EVEN);
        BigDecimal perfFee = request.netNewProfits().compareTo(BigDecimal.ZERO) > 0
                ? request.netNewProfits().multiply(BigDecimal.valueOf(request.performanceFeePct()))
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_EVEN)
                : BigDecimal.ZERO;
        BigDecimal nav = request.grossAssetValue().subtract(mgmtFee).subtract(perfFee).setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal navPerShare = nav.divide(BigDecimal.valueOf(request.sharesOutstanding()), 4, RoundingMode.HALF_EVEN);
        return new NavResponse(request.fundId(), request.grossAssetValue(), mgmtFee, perfFee, nav, navPerShare);
    }

    public record NavRequest(
            @NotBlank String fundId,
            BigDecimal grossAssetValue,
            BigDecimal netNewProfits,
            double managementFeeBps,
            double performanceFeePct,
            @Positive double sharesOutstanding) {}

    public record NavResponse(
            String fundId,
            BigDecimal grossAssetValue,
            BigDecimal managementFee,
            BigDecimal performanceFee,
            BigDecimal netAssetValue,
            BigDecimal navPerShare) {}
}
