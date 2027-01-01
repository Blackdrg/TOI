package com.finops.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.http.MediaType;

import com.finops.platform.TestUserBootstrap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
@org.springframework.transaction.annotation.Transactional
class EndpointSecuritySweepTest {

    record Rule(String rightUser, String rightPass, String wrongUser, String wrongPass, boolean tenantScoped, boolean mfaRequired) {
        static Rule adminOnly(boolean tenantScoped) {
            return new Rule("admin1", "change-me-admin", "trader1", "change-me-trader", tenantScoped, false);
        }
        static Rule adminMfa(boolean tenantScoped) {
            return new Rule("admin1", "change-me-admin", "trader1", "change-me-trader", tenantScoped, true);
        }
        static Rule publicEndpoint() {
            return new Rule(null, null, null, null, false, false);
        }
        static Rule anyAuthenticated() {
            return new Rule("trader1", "change-me-trader", null, null, false, false);
        }
        static Rule opsMaker() {
            return new Rule("ops_maker", "change-me-maker", "trader1", "change-me-trader", true, false);
        }
        static Rule opsChecker() {
            return new Rule("ops_checker", "change-me-checker", "trader1", "change-me-trader", true, false);
        }
        static Rule opsCheckerMfa() {
            return new Rule("ops_checker", "change-me-checker", "trader1", "change-me-trader", true, true);
        }
        static Rule compliance() {
            return new Rule("compliance1", "change-me-compliance", "trader1", "change-me-trader", true, false);
        }
        static Rule complianceMfa() {
            return new Rule("compliance1", "change-me-compliance", "trader1", "change-me-trader", true, true);
        }
        static Rule trader(boolean tenantScoped) {
            return new Rule("trader1", "change-me-trader", "ops_checker", "change-me-checker", tenantScoped, false);
        }
        static Rule allFiveRoles(boolean tenantScoped) {
            return new Rule("ops_checker", "change-me-checker", "norole_user", "change-me-norole", tenantScoped, false);
        }
    }

    private static final Map<String, Rule> RULES = Map.ofEntries(
            Map.entry("POST /api/v1/auth/login", Rule.publicEndpoint()),
            Map.entry("GET /api/v1/auth/me", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/auth/change-password", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/auth/mfa/confirm", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/audit", Rule.adminOnly(false)),
            Map.entry("GET /api/v1/audit/verify", Rule.adminOnly(false)),
            Map.entry("POST /api/v1/users", Rule.adminMfa(false)),
            Map.entry("POST /api/v1/users/{username}/mfa/unlock", Rule.adminMfa(false)),
            Map.entry("POST /api/v1/users/{username}/mfa/enroll", Rule.adminMfa(false)),
            Map.entry("POST /api/v1/users/{username}/mfa/verify", Rule.allFiveRoles(false)),
            Map.entry("GET /api/v1/execution/kill-switch/status", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/execution/kill-switch/activate", new Rule("trader1", "change-me-trader", "ops_maker", "change-me-maker", true, false)),
            Map.entry("POST /api/v1/execution/kill-switch/reset", Rule.opsCheckerMfa()),
            Map.entry("POST /api/v1/execution/orders", new Rule("trader1", "change-me-trader", "ops_checker", "change-me-checker", true, true)),
            Map.entry("POST /api/v1/execution/orders/{orderId}/fills", Rule.trader(true)),
            Map.entry("POST /api/v1/execution/orders/{orderId}/cancel", Rule.trader(true)),
            Map.entry("POST /api/v1/execution/orders/{orderId}/replace", Rule.trader(true)),
            Map.entry("POST /api/v1/execution/schedule/almgren-chriss", Rule.trader(false)),
            Map.entry("GET /api/v1/approvals/pending", Rule.opsChecker()),
            Map.entry("POST /api/v1/approvals", Rule.opsMaker()),
            Map.entry("POST /api/v1/approvals/{approvalId}/decide", Rule.opsChecker()),
            Map.entry("GET /api/v1/data-quality/conflicts/open", Rule.opsMaker()),
            Map.entry("POST /api/v1/data-quality/ingest", Rule.opsMaker()),
            Map.entry("POST /api/v1/data-quality/ingest-sftp", Rule.opsMaker()),
            Map.entry("POST /api/v1/data-quality/conflicts/{conflictId}/resolve", Rule.opsCheckerMfa()),
            Map.entry("POST /api/v1/data-quality/identifiers/symbol-change", Rule.opsMaker()),
            Map.entry("GET /api/v1/data-quality/prices/{instrumentId}", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/reconciliation/exceptions/open", Rule.opsMaker()),
            Map.entry("POST /api/v1/reconciliation/confirmations", Rule.opsMaker()),
            Map.entry("POST /api/v1/reconciliation/run", Rule.opsMaker()),
            Map.entry("POST /api/v1/reconciliation/exceptions/{exceptionId}/decide", Rule.opsCheckerMfa()),
            Map.entry("POST /api/v1/reconciliation/positions/reconcile", Rule.opsMaker()),
            Map.entry("POST /api/v1/reconciliation/cash/reconcile", Rule.opsMaker()),
            Map.entry("POST /api/v1/reconciliation/fail-model/train", Rule.opsMaker()),
            Map.entry("POST /api/v1/risk/exposure", Rule.trader(true)),
            Map.entry("POST /api/v1/risk/var", Rule.trader(true)),
            Map.entry("POST /api/v1/risk/stress", Rule.trader(true)),
            Map.entry("POST /api/v1/risk/options/price", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/risk/options/implied-vol", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/risk/backtest", Rule.trader(false)),
            Map.entry("POST /api/v1/risk/overrides/request", Rule.trader(true)),
            Map.entry("POST /api/v1/risk/overrides/{overrideId}/approve", Rule.compliance()),
            Map.entry("POST /api/v1/surveillance/rules", Rule.compliance()),
            Map.entry("POST /api/v1/surveillance/rules/{ruleId}/approve", Rule.compliance()),
            Map.entry("POST /api/v1/surveillance/events", Rule.trader(true)),
            Map.entry("POST /api/v1/surveillance/scan", Rule.compliance()),
            Map.entry("POST /api/v1/surveillance/cases/{caseId}/decide", Rule.compliance()),
            Map.entry("GET /api/v1/surveillance/metrics", Rule.compliance()),
            Map.entry("GET /api/v1/surveillance/reports", Rule.compliance()),
            Map.entry("POST /api/v1/trades", Rule.trader(true)),
            Map.entry("GET /api/v1/trades/{tradeId}", Rule.allFiveRoles(true)),
            Map.entry("GET /api/v1/trades/pnl", Rule.allFiveRoles(true)),
            Map.entry("GET /api/v1/positions/replay", Rule.allFiveRoles(true)),
            Map.entry("POST /api/v1/trades/{tradeId}/cancel", Rule.adminOnly(true)),
            Map.entry("GET /api/v1/fx/convert", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/workspace/layout", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/workspace/layout", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/workspace/commands", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/workspace/commands", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/approvals/{requestId}/decide", Rule.opsCheckerMfa()),
            Map.entry("POST /api/v1/risk/overrides/{requestId}/approve", Rule.complianceMfa()),
            Map.entry("POST /api/v1/surveillance/rules/{ruleVersionId}/approve", Rule.complianceMfa()),
            Map.entry("POST /api/v1/trades/{tradeId}/amend", Rule.adminOnly(true)),
            Map.entry("GET /api/v1/stream/snapshot", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/stream/gap", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/stream/ws-ticket", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/stream/publish", new Rule("feed_service", "change-me-feed", "trader1", "change-me-trader", false, false)),
            Map.entry("PUT /api/v1/workspace/layout", Rule.anyAuthenticated()),
            Map.entry("GET /ws/stream", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/execution/rfq", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/execution/rfq", new Rule("trader1", "change-me-trader", "ops_checker", "change-me-checker", true, false)),
            Map.entry("GET /api/v1/referencedata/screener", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/risk/rebalance", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/risk/what-if", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/chat/send", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/chat/messages", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/news", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/risk/fixed-income/analytics", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/referencedata/corporate-actions/split", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/ledger/nav", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/webhooks/register", new Rule("ops_maker", "change-me-maker", "trader1", "change-me-trader", true, false)),
            Map.entry("GET /api/v1/webhooks", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/webhooks/deliveries", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/execution/orders", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/kb/search", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/data/instruments", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/data/funds", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/data/snapshots", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/data/watchlists", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/data/tickets", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/data/agreements", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/data/notifications", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/surveillance/alerts", Rule.compliance()),
            Map.entry("GET /api/v1/chat/channels", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/chat/channels", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/chat/channels/{channelId}/messages", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/chat/channels/{channelId}/messages", Rule.anyAuthenticated()),
            Map.entry("GET /api/v1/execution/orders/paged", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/execution/orders/{orderId}/simulate-autofill", Rule.trader(false)),
            Map.entry("POST /api/v1/reconciliation/import-three-file", Rule.opsMaker()),
            Map.entry("POST /api/v1/ai/ask", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/ai/ask/stream", Rule.anyAuthenticated()),
            Map.entry("POST /api/v1/tenants/provision", Rule.adminOnly(false)),
            Map.entry("GET /api/v1/tenants/{tenantId}/metering", Rule.compliance())
    );

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Autowired
    private UserManagementService userManagementService;

    @Autowired
    private TotpMfaService totpMfaService;

    @Autowired
    private AesGcmEncryptionService encryptionService;

    @Autowired
    private com.finops.platform.referencedata.AccountRepository accountRepository;

    @Test
    void everyEndpointHasDeclaredRuleAndEnforces401And403() throws Exception {
        if (!userRepository.existsById("norole_user")) {
            var now = java.time.Instant.now();
            userRepository.saveAndFlush(new PlatformUser(
                    "norole_user", passwordEncoder.encode("change-me-norole"), "", "TENANT-1",
                    true, new com.finops.platform.common.BitemporalTimestamp(now, now)));
        }
        if (!accountRepository.existsById("ACC-SWEEP-T1")) {
            var now = java.time.Instant.now();
            accountRepository.saveAndFlush(new com.finops.platform.referencedata.Account(
                    "ACC-SWEEP-T1", "Sweep T1", "USD", "TENANT-1",
                    new com.finops.platform.common.BitemporalTimestamp(now, now)));
        }
        Map<String, String> discovered = new TreeMap<>();
        for (var entry : handlerMapping.getHandlerMethods().entrySet()) {
            Set<String> patterns = entry.getKey().getPatternValues();
            Set<RequestMethod> methods = entry.getKey().getMethodsCondition().getMethods();
            for (String pattern : patterns) {
                if (!pattern.startsWith("/api/")) {
                    continue;
                }
                if (methods.isEmpty()) {
                    discovered.put("GET " + pattern, pattern);
                } else {
                    for (RequestMethod m : methods) {
                        discovered.put(m.name() + " " + pattern, pattern);
                    }
                }
            }
        }
        // /ws/stream is a WebSocket upgrade endpoint using one-time ticket auth (tested in MarketStreamWebSocketTest)

        System.out.println("=== ENDPOINT SECURITY SWEEP (" + discovered.size() + " endpoints) ===");
        List<String> missingRules = new ArrayList<>();
        for (String key : discovered.keySet()) {
            System.out.println("  " + key);
            if (!RULES.containsKey(key)) {
                missingRules.add(key);
            }
        }
        assertThat(missingRules).as("Endpoints missing security rule").isEmpty();

        List<String> failures = new ArrayList<>();
        for (var entry : discovered.entrySet()) {
            String key = entry.getKey();
            String method = key.substring(0, key.indexOf(' '));
            String resolved = entry.getValue()
                    .replace("{username}", key.contains("/mfa/unlock") ? "ops_maker" : (key.contains("/mfa/enroll") ? "admin1" : "ops_checker"))
                    .replaceAll("\\{[^}]+\\}", "1");
            Rule rule = RULES.get(key);
            if (rule.rightUser() == null) {
                System.out.println("  PASS: " + key + " (public)");
                continue;
            }
            boolean ok = true;

            // 1. Unauthenticated -> 401
            int unauthStatus = mockMvc.perform(buildReq(method, resolved)).andReturn().getResponse().getStatus();
            if (unauthStatus != 401) {
                String msg = "FAIL " + key + " | user=anonymous | expected=401 | actual=" + unauthStatus;
                System.out.println("  " + msg);
                failures.add(msg);
                ok = false;
            }

            // 2. Wrong role -> 403 (when endpoint is role-restricted)
            if (rule.wrongUser() != null) {
                var res = mockMvc.perform(buildReq(method, resolved)
                                .with(httpBasic(rule.wrongUser(), rule.wrongPass())))
                        .andReturn().getResponse();
                if (res.getStatus() != 403) {
                    String msg = "FAIL " + key + " | user=" + rule.wrongUser()
                            + " | expected=403 | actual=" + res.getStatus()
                            + " | body=" + res.getContentAsString();
                    System.out.println("  " + msg);
                    failures.add(msg);
                    ok = false;
                }
            }

            // 3. Right role -> not 401/403 (send valid X-MFA-Code if mfaRequired)
            var rightReq = buildReq(method, resolved).with(httpBasic(rule.rightUser(), rule.rightPass()));
            if (rule.mfaRequired()) {
                String secret = "JBSWY3DPEHPK3PXP";
                var u = userRepository.findById(rule.rightUser()).orElseThrow();
                u.configureMfa(encryptionService.encrypt(secret));
                u.setLastTotpStep(null);
                u.setMfaFailureCount(0);
                u.setMfaLockedUntil(null);
                userRepository.saveAndFlush(u);
                int code = totpMfaService.generateCodeForStep(secret, java.time.Instant.now().getEpochSecond() / 30L);
                rightReq.header("X-MFA-Code", String.valueOf(code));
            }
            var rightRes = mockMvc.perform(rightReq).andReturn().getResponse();
            boolean disabledDirect = key.equals("POST /api/v1/trades/{tradeId}/cancel")
                    || key.equals("POST /api/v1/trades/{tradeId}/amend");
            if (disabledDirect) {
                if (rightRes.getStatus() != 403) {
                    String msg = "FAIL " + key + " | user=" + rule.rightUser()
                            + " | expected=403 (disabled direct) | actual=" + rightRes.getStatus();
                    System.out.println("  " + msg);
                    failures.add(msg);
                    ok = false;
                }
            } else if (rightRes.getStatus() == 401 || rightRes.getStatus() == 403) {
                String msg = "FAIL " + key + " | user=" + rule.rightUser()
                        + " | expected=non-401/403 | actual=" + rightRes.getStatus()
                        + " | body=" + rightRes.getContentAsString();
                System.out.println("  " + msg);
                failures.add(msg);
                ok = false;
            }
            if (ok) {
                System.out.println("  PASS: " + key + " (401/403/right-role=" + rule.rightUser() + ")");
            }
        }
        System.out.println("=== TOTAL ENDPOINTS VERIFIED: " + discovered.size() + " | FAILURES: " + failures.size() + " ===");
        assertThat(failures).isEmpty();
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder buildReq(String method, String path) {
        if ("POST".equals(method)) {
            return post(path).contentType(MediaType.APPLICATION_JSON).content("{\"accountId\":\"ACC-SWEEP-T1\"}");
        }
        if ("PUT".equals(method)) {
            return put(path).contentType(MediaType.APPLICATION_JSON).content("{\"accountId\":\"ACC-SWEEP-T1\"}");
        }
        return get(path);
    }
}
