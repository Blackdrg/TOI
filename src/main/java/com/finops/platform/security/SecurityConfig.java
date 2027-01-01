package com.finops.platform.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] ALL_ROLES = {"TRADER", "OPS_MAKER", "OPS_CHECKER", "COMPLIANCE_OFFICER", "ADMIN"};

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AuthRateLimitFilter authRateLimitFilter,
            BearerTokenAuthFilter bearerTokenAuthFilter,
            PasswordChangeEnforcementFilter passwordChangeEnforcementFilter)
            throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(authRateLimitFilter, BasicAuthenticationFilter.class)
                .addFilterBefore(bearerTokenAuthFilter, BasicAuthenticationFilter.class)
                .addFilterAfter(passwordChangeEnforcementFilter, BasicAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers("/actuator/**").hasAnyRole("ADMIN", "OPS_CHECKER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/me").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/change-password", "/api/v1/auth/mfa/confirm", "/api/v1/auth/webauthn/challenge").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/webhooks").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/audit", "/api/v1/audit/verify").hasAnyRole("ADMIN", "COMPLIANCE_OFFICER", "OPS_CHECKER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/users").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/users/*/mfa/unlock").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/users/*/mfa/enroll", "/api/v1/users/*/mfa/verify").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.GET, "/api/v1/execution/kill-switch/status", "/api/v1/execution/orders", "/api/v1/execution/rfq", "/api/v1/referencedata/screener", "/api/v1/chat/messages", "/api/v1/news", "/api/v1/webhooks", "/api/v1/webhooks/deliveries", "/api/v1/kb/search", "/api/v1/data/**", "/api/v1/ledger/positions").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/v1/chat/send", "/api/v1/risk/fixed-income/analytics", "/api/v1/referencedata/corporate-actions/split", "/api/v1/ledger/nav").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.GET, "/api/v1/chat/channels", "/api/v1/chat/channels/*/messages", "/api/v1/execution/orders/paged").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/v1/chat/channels", "/api/v1/chat/channels/*/messages", "/api/v1/ai/ask", "/api/v1/ai/ask/stream").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/v1/execution/orders/*/simulate-autofill").hasAnyRole("TRADER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/reconciliation/import-three-file").hasAnyRole("OPS_MAKER", "OPS_CHECKER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/tenants/provision").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/tenants/*/metering").hasAnyRole("ADMIN", "COMPLIANCE_OFFICER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/webhooks/register").hasAnyRole("OPS_MAKER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/execution/kill-switch/activate").hasAnyRole("TRADER", "OPS_CHECKER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/execution/kill-switch/reset").hasAnyRole("OPS_CHECKER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/execution/orders", "/api/v1/execution/orders/*/fills", "/api/v1/execution/orders/*/cancel", "/api/v1/execution/orders/*/replace", "/api/v1/execution/schedule/almgren-chriss", "/api/v1/execution/rfq").hasAnyRole("TRADER", "OPS_MAKER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/approvals/pending").hasAnyRole("OPS_MAKER", "OPS_CHECKER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/approvals").hasAnyRole("OPS_MAKER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/approvals/*/decide").hasAnyRole("OPS_CHECKER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/data-quality/conflicts/open").hasAnyRole("OPS_MAKER", "OPS_CHECKER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/data-quality/ingest", "/api/v1/data-quality/ingest-sftp", "/api/v1/data-quality/identifiers/symbol-change").hasAnyRole("OPS_MAKER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/data-quality/conflicts/*/resolve").hasAnyRole("OPS_CHECKER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/data-quality/prices/*").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.GET, "/api/v1/reconciliation/exceptions/open").hasAnyRole("OPS_MAKER", "OPS_CHECKER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/reconciliation/confirmations", "/api/v1/reconciliation/run", "/api/v1/reconciliation/positions/reconcile", "/api/v1/reconciliation/cash/reconcile", "/api/v1/reconciliation/fail-model/train").hasAnyRole("OPS_MAKER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/reconciliation/exceptions/*/decide").hasAnyRole("OPS_CHECKER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/risk/exposure", "/api/v1/risk/var", "/api/v1/risk/stress", "/api/v1/risk/backtest", "/api/v1/risk/overrides/request", "/api/v1/risk/what-if", "/api/v1/risk/rebalance").hasAnyRole("TRADER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/risk/options/price", "/api/v1/risk/options/implied-vol").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/v1/risk/overrides/*/approve").hasAnyRole("COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/surveillance/rules", "/api/v1/surveillance/rules/*/approve", "/api/v1/surveillance/scan", "/api/v1/surveillance/cases/*/decide").hasAnyRole("COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/surveillance/events").hasAnyRole("TRADER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/surveillance/metrics", "/api/v1/surveillance/reports", "/api/v1/surveillance/alerts").hasAnyRole("COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/trades").hasAnyRole("TRADER", "OPS_MAKER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/trades/*", "/api/v1/trades/pnl", "/api/v1/positions/replay", "/api/v1/fx/convert").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.GET, "/api/v1/stream/snapshot").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.GET, "/api/v1/stream/gap").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/v1/stream/ws-ticket").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/v1/stream/publish").hasRole("FEED_SERVICE")
                        .requestMatchers("/api/v1/workspace/**").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/v1/desk/rfq").hasAnyRole("TRADER", "OPS_MAKER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/desk/rfq", "/api/v1/desk/news").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/v1/desk/chat").hasAnyRole(ALL_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/v1/desk/nav").hasAnyRole("OPS_MAKER", "OPS_CHECKER", "COMPLIANCE_OFFICER", "ADMIN")
                        .requestMatchers("/ws/stream").permitAll()
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
