package com.finops.platform.execution;

import com.finops.platform.ledger.Side;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/execution")
public class ExecutionController {

    private final OrderExecutionService executionService;
    private final KillSwitchService killSwitchService;
    private final ExecutionAlgorithmEngine algoEngine;
    private final com.finops.platform.security.UserManagementService userManagementService;
    private final com.finops.platform.security.TenantAccessService tenantAccessService;

    public ExecutionController(
            OrderExecutionService executionService,
            KillSwitchService killSwitchService,
            ExecutionAlgorithmEngine algoEngine,
            com.finops.platform.security.UserManagementService userManagementService,
            com.finops.platform.security.TenantAccessService tenantAccessService) {
        this.executionService = executionService;
        this.killSwitchService = killSwitchService;
        this.algoEngine = algoEngine;
        this.userManagementService = userManagementService;
        this.tenantAccessService = tenantAccessService;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TRADER', 'ADMIN')")
    public ExecutionOrder submitOrder(@Valid @RequestBody SubmitOrderRequest req, Principal principal) {
        return executionService.submitOrder(
                new OrderExecutionService.SubmitOrderCommand(
                        req.clientOrderId(),
                        req.accountId(),
                        req.instrumentId(),
                        req.side(),
                        req.quantity(),
                        req.limitPrice(),
                        req.decisionPrice(),
                        req.referencePrice(),
                        req.currentPositionQty(),
                        req.strategy(),
                        req.targetVenue()),
                principal.getName());
    }

    @PostMapping("/orders/{orderId}/fills")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'ADMIN')")
    public ExecutionFill recordFill(
            @PathVariable String orderId,
            @Valid @RequestBody RecordFillRequest req,
            Principal principal) {
        return executionService.recordFill(orderId, req.venue(), req.quantity(), req.price(), principal.getName());
    }

    @PostMapping("/orders/{orderId}/cancel")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_CHECKER', 'ADMIN')")
    public ExecutionOrder cancelOrder(
            @PathVariable String orderId,
            @RequestBody(required = false) Map<String, String> body,
            Principal principal) {
        String reason = body != null ? body.getOrDefault("reason", "Trader cancel") : "Trader cancel";
        return executionService.cancelOrder(orderId, reason, principal.getName());
    }

    @PostMapping("/orders/{orderId}/replace")
    @PreAuthorize("hasAnyRole('TRADER', 'ADMIN')")
    public ExecutionOrder replaceOrder(
            @PathVariable String orderId,
            @Valid @RequestBody ReplaceOrderRequest req,
            Principal principal) {
        return executionService.replaceOrder(
                orderId, req.newQuantity(), req.newLimitPrice(), req.referencePrice(), principal.getName());
    }

    @PostMapping("/kill-switch/activate")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public Map<String, Object> activateKillSwitch(
            @RequestBody Map<String, String> body,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-MFA-Code", required = false) Integer mfaCode,
            Principal principal) {
        userManagementService.assertMfaVerifiedIfEnabled(principal.getName(), mfaCode);
        String reason = body.getOrDefault("reason", "Manual kill switch");
        int cancelled = executionService.activateKillSwitchAndCancelOpenOrders(principal.getName(), reason);
        return Map.of("killSwitchActive", true, "cancelledOrders", cancelled);
    }

    @PostMapping("/kill-switch/reset")
    @PreAuthorize("hasAnyRole('OPS_CHECKER', 'ADMIN')")
    public KillSwitchService.Status resetKillSwitch(
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-MFA-Code", required = false) Integer mfaCode,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        userManagementService.assertMfaVerified(actor, mfaCode);
        killSwitchService.resetKillSwitch();
        return killSwitchService.status();
    }

    @GetMapping("/kill-switch/status")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public KillSwitchService.Status killSwitchStatus(Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        return killSwitchService.status();
    }

    @PostMapping("/schedule/almgren-chriss")
    @PreAuthorize("hasAnyRole('TRADER', 'ADMIN')")
    public List<Double> almgrenChriss(@RequestBody AlmgrenChrissRequest req, Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        return algoEngine.almgrenChrissSchedule(req.totalQty(), req.horizonT(), req.kappa(), req.numSlices());
    }

    public record SubmitOrderRequest(
            @NotBlank String clientOrderId,
            @NotBlank String accountId,
            @NotBlank String instrumentId,
            @NotNull Side side,
            @NotNull BigDecimal quantity,
            @NotNull BigDecimal limitPrice,
            @NotNull BigDecimal decisionPrice,
            BigDecimal referencePrice,
            BigDecimal currentPositionQty,
            @NotNull ExecutionStrategy strategy,
            @NotBlank String targetVenue) {
    }

    public record RecordFillRequest(
            @NotBlank String venue,
            @NotNull BigDecimal quantity,
            @NotNull BigDecimal price) {
    }

    public record ReplaceOrderRequest(
            @NotNull BigDecimal newQuantity,
            @NotNull BigDecimal newLimitPrice,
            BigDecimal referencePrice) {
    }

    public record AlmgrenChrissRequest(double totalQty, double horizonT, double kappa, int numSlices) {
    }
}
