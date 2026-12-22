package com.finops.platform.execution;

import com.finops.platform.security.AesGcmEncryptionService;
import com.finops.platform.security.TenantAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/desk")
public class InstitutionalDeskController {

    private final AesGcmEncryptionService encryptionService;
    private final TenantAccessService tenantAccessService;
    private final List<Map<String, Object>> rfqBook = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> chatArchive = new CopyOnWriteArrayList<>();

    public InstitutionalDeskController(
            AesGcmEncryptionService encryptionService,
            TenantAccessService tenantAccessService) {
        this.encryptionService = encryptionService;
        this.tenantAccessService = tenantAccessService;
    }

    @PostMapping("/rfq")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'ADMIN')")
    public Map<String, Object> createRfq(@Valid @RequestBody RfqRequest req, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        Map<String, Object> rfq = Map.of(
                "rfqId", "RFQ-" + UUID.randomUUID().toString().substring(0, 8),
                "symbol", req.symbol(),
                "quantity", req.quantity(),
                "side", req.side(),
                "dealerQuote", req.limitPrice().setScale(2, RoundingMode.HALF_EVEN),
                "status", "QUOTED",
                "createdBy", actor,
                "timestamp", Instant.now().toString()
        );
        rfqBook.add(rfq);
        return rfq;
    }

    @GetMapping("/rfq")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<Map<String, Object>> listRfqs() {
        return List.copyOf(rfqBook);
    }

    @PostMapping("/chat")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public Map<String, Object> sendEncryptedChat(@Valid @RequestBody ChatRequest req, Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        String ciphertext = encryptionService.encrypt(req.message());
        Map<String, Object> msg = Map.of(
                "messageId", "MSG-" + UUID.randomUUID().toString().substring(0, 8),
                "channel", req.channel(),
                "sender", actor,
                "ciphertext", ciphertext,
                "timestamp", Instant.now().toString()
        );
        chatArchive.add(msg);
        return msg;
    }

    @GetMapping("/news")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<Map<String, Object>> getNews(@RequestParam(defaultValue = "NVDA") String symbol) {
        return List.of(Map.of(
                "symbol", symbol,
                "headline", symbol + " Institutional Flow & Volatility Update",
                "source", "FINOPS_WIRE",
                "timestamp", Instant.now().toString()
        ));
    }

    @PostMapping("/nav")
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public Map<String, Object> calculateNav(@Valid @RequestBody NavRequest req) {
        BigDecimal netAssets = req.grossAssets().subtract(req.liabilities()).subtract(req.accruedFees());
        BigDecimal navPerShare = netAssets.divide(req.sharesOutstanding(), 4, RoundingMode.HALF_EVEN);
        return Map.of("fundId", req.fundId(), "netAssets", netAssets, "navPerShare", navPerShare);
    }

    public record RfqRequest(@NotBlank String symbol, @Positive long quantity, @NotBlank String side, @Positive BigDecimal limitPrice) {
    }

    public record ChatRequest(@NotBlank String channel, @NotBlank String message) {
    }

    public record NavRequest(@NotBlank String fundId, BigDecimal grossAssets, BigDecimal liabilities, BigDecimal accruedFees, @Positive BigDecimal sharesOutstanding) {
    }
}
