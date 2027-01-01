package com.finops.platform.workspace;

import com.finops.platform.connectors.LlmProviderAdapter;
import com.finops.platform.execution.ExecutionOrderRepository;
import com.finops.platform.reconciliation.ExceptionStatus;
import com.finops.platform.reconciliation.ReconciliationExceptionRepository;
import com.finops.platform.security.TenantAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Ask AI endpoint grounded in the authenticated tenant's live operational data and wired to
 * {@link LlmProviderAdapter}.
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AskAiController {

    private final TenantAccessService tenantAccessService;
    private final ExecutionOrderRepository orderRepository;
    private final ReconciliationExceptionRepository exceptionRepository;
    private final LlmProviderAdapter llmAdapter;

    public AskAiController(
            TenantAccessService tenantAccessService,
            ExecutionOrderRepository orderRepository,
            ReconciliationExceptionRepository exceptionRepository,
            LlmProviderAdapter llmAdapter) {
        this.tenantAccessService = tenantAccessService;
        this.orderRepository = orderRepository;
        this.exceptionRepository = exceptionRepository;
        this.llmAdapter = llmAdapter;
    }

    @PostMapping("/ask")
    @PreAuthorize("isAuthenticated()")
    public AskAiResponse ask(@Valid @RequestBody AskAiRequest req, Principal principal) {
        String systemContext = buildTenantContext(principal.getName());
        String answer = llmAdapter.execute(new LlmProviderAdapter.LlmRequest(systemContext, req.prompt().trim()));
        return new AskAiResponse(
                answer,
                List.of("execution_orders", "reconciliation_exceptions"),
                Instant.now());
    }

    @PostMapping(value = "/ask/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("isAuthenticated()")
    public SseEmitter askStream(@Valid @RequestBody AskAiRequest req, Principal principal) {
        SseEmitter emitter = new SseEmitter(30_000L);
        String systemContext = buildTenantContext(principal.getName());
        try {
            String answer = llmAdapter.execute(new LlmProviderAdapter.LlmRequest(systemContext, req.prompt().trim()));
            emitter.send(SseEmitter.event().name("token").data(answer));
            emitter.send(SseEmitter.event().name("done").data("[DONE]"));
            emitter.complete();
        } catch (IOException | RuntimeException ex) {
            emitter.completeWithError(ex);
        }
        return emitter;
    }

    private String buildTenantContext(String username) {
        String tenantId = tenantAccessService.requireUser(username).getTenantId();
        long openExceptions = exceptionRepository.findAll().stream()
                .filter(ex -> ex.getStatus() == ExceptionStatus.OPEN)
                .count();
        long totalOrders = orderRepository.count();
        return String.format(
                "You are an institutional financial assistant for tenant %s. Live metrics: %d execution orders, %d open reconciliation exceptions. Cite sources.",
                tenantId, totalOrders, openExceptions);
    }

    public record AskAiRequest(@NotBlank String prompt) {}

    public record AskAiResponse(String answer, List<String> sources, Instant timestamp) {}
}
