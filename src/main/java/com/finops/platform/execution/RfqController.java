package com.finops.platform.execution;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
@RequestMapping("/api/v1/execution/rfq")
public class RfqController {

    private final List<RfqResponse> rfqHistory = new CopyOnWriteArrayList<>();

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'ADMIN')")
    public RfqResponse requestQuote(@Valid @RequestBody RfqRequest request, Principal principal) {
        String rfqId = "RFQ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        BigDecimal spreadBps = BigDecimal.valueOf(request.quantity() > 10_000 ? 8 : 3);
        BigDecimal multiplier = request.side().equalsIgnoreCase("BUY")
                ? BigDecimal.ONE.add(spreadBps.divide(BigDecimal.valueOf(10_000), 6, RoundingMode.HALF_EVEN))
                : BigDecimal.ONE.subtract(spreadBps.divide(BigDecimal.valueOf(10_000), 6, RoundingMode.HALF_EVEN));
        BigDecimal dealerQuote = BigDecimal.valueOf(request.referencePrice())
                .multiply(multiplier)
                .setScale(4, RoundingMode.HALF_EVEN);
        RfqResponse response = new RfqResponse(
                rfqId,
                request.symbol(),
                request.quantity(),
                request.side().toUpperCase(),
                dealerQuote,
                "QUOTED",
                principal != null ? principal.getName() : "system",
                Instant.now().toString()
        );
        rfqHistory.add(response);
        return response;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<RfqResponse> listRfqs() {
        return List.copyOf(rfqHistory);
    }

    public record RfqRequest(
            @NotBlank String symbol,
            @Positive double quantity,
            @NotBlank String side,
            @Positive double referencePrice) {
    }

    public record RfqResponse(
            String rfqId,
            String symbol,
            double quantity,
            String side,
            BigDecimal dealerQuote,
            String status,
            String requestedBy,
            String quotedAt) {
    }
}
