package com.finops.platform.common;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/kb")
public class KnowledgeBaseController {

    private static final List<KbArticle> ARTICLES = List.of(
            new KbArticle("KB-01", "Terminal Mnemonics", "Use EQ, RISK, SURV, RECON, EXEC, RFQ, CHAT, NEWS in the command bar."),
            new KbArticle("KB-02", "Maker-Checker Approvals", "Trade cancel/amend and VaR overrides require 4-eyes approval with TOTP MFA."),
            new KbArticle("KB-03", "Risk & VaR Models", "Supports Historical, Parametric, Cholesky Monte Carlo, Component VaR, LVaR, and Fixed-Income Duration."),
            new KbArticle("KB-04", "Audit Chain Verification", "GET /api/v1/audit/verify validates the SHA-256 tamper-evident ledger chain.")
    );

    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<KbArticle> search(@RequestParam(required = false) String q) {
        if (q == null || q.isBlank()) {
            return ARTICLES;
        }
        String needle = q.toLowerCase();
        return ARTICLES.stream()
                .filter(a -> a.title().toLowerCase().contains(needle) || a.summary().toLowerCase().contains(needle))
                .toList();
    }

    public record KbArticle(String id, String title, String summary) {}
}
