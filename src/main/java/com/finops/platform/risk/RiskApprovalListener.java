package com.finops.platform.risk;

import com.finops.platform.workflow.ApprovalGrantedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Grants time-limited VaR breach overrides after four-eyes maker-checker + MFA approval.
 */
@Component
public class RiskApprovalListener {

    private final RiskManagementService riskManagementService;
    private final ObjectMapper objectMapper;

    public RiskApprovalListener(RiskManagementService riskManagementService, ObjectMapper objectMapper) {
        this.riskManagementService = riskManagementService;
        this.objectMapper = objectMapper;
    }

    @EventListener
    public void onApprovalGranted(ApprovalGrantedEvent event) {
        if ("RISK_VAR_OVERRIDE".equals(event.requestType())) {
            JsonNode node = objectMapper.readTree(event.payload());
            String accountId = node.hasNonNull("accountId") ? node.get("accountId").asText() : event.entityId();
            int durationMinutes = node.has("durationMinutes") ? node.get("durationMinutes").asInt(30) : 30;
            String reason = node.hasNonNull("reason") ? node.get("reason").asText() : event.payload();
            riskManagementService.grantVarOverride(accountId, event.maker(), event.checker(), reason, durationMinutes);
        }
    }
}
