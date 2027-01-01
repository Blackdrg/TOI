package com.finops.platform.referencedata;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Deterministic, idempotent demo dataset seeder for Phase 2 tables.
 * Populates instrument master, funds, daily snapshots, watchlists, tickets,
 * agreements, notifications, and fundamentals on a fresh install.
 */
@Component
@Profile("demo")
public class DemoDataSeeder {

    private final JdbcTemplate jdbc;

    public DemoDataSeeder(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    public void seedIfEmpty() {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM instrument_master", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        jdbc.update(
                "INSERT INTO instrument_master (instrument_id, symbol, name, sector, industry, country, rating, issuer, instrument_type, currency) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "INST-NVDA", "NVDA", "NVIDIA Corp", "Technology", "Semiconductors", "US", "AA-", "NVIDIA", "EQUITY", "USD");
        jdbc.update(
                "INSERT INTO instrument_master (instrument_id, symbol, name, sector, industry, country, rating, issuer, instrument_type, currency) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "INST-AAPL", "AAPL", "Apple Inc", "Technology", "Consumer Hardware", "US", "AA+", "Apple", "EQUITY", "USD");
        jdbc.update(
                "INSERT INTO instrument_master (instrument_id, symbol, name, sector, industry, country, rating, issuer, instrument_type, currency) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "INST-MSFT", "MSFT", "Microsoft Corp", "Technology", "Enterprise Software", "US", "AAA", "Microsoft", "EQUITY", "USD");
        jdbc.update(
                "INSERT INTO instrument_master (instrument_id, symbol, name, sector, industry, country, rating, issuer, instrument_type, currency) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "INST-TSLA", "TSLA", "Tesla Inc", "Consumer Discretionary", "Automobiles", "US", "BBB", "Tesla", "EQUITY", "USD");
        jdbc.update(
                "INSERT INTO instrument_master (instrument_id, symbol, name, sector, industry, country, rating, issuer, instrument_type, currency) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "INST-JPM", "JPM", "JPMorgan Chase & Co", "Financials", "Diversified Banks", "US", "A+", "JPMorgan", "EQUITY", "USD");

        String[] sectors = {"Technology", "Financials", "Healthcare", "Consumer Discretionary", "Industrials", "Energy"};
        String[] industries = {"Semiconductors", "Diversified Banks", "Biotechnology", "Automobiles", "Aerospace", "Integrated Oil"};
        String[] ratings = {"AAA", "AA+", "AA-", "A+", "A", "BBB+", "BBB"};
        java.util.Random rng = new java.util.Random(42L);

        for (int i = 6; i <= 300; i++) {
            String sym = String.format("TOI%03d", i);
            String sector = sectors[i % sectors.length];
            String industry = industries[i % industries.length];
            String rating = ratings[i % ratings.length];
            jdbc.update(
                    "INSERT INTO instrument_master (instrument_id, symbol, name, sector, industry, country, rating, issuer, instrument_type, currency) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    "INST-" + sym, sym, sym + " Corp", sector, industry, "US", rating, sym + " Holdings", "EQUITY", "USD");
            jdbc.update(
                    "INSERT INTO research_fundamentals (instrument_id, pe_ratio, market_cap, dividend_yield, short_interest_pct, insider_net_shares, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    "INST-" + sym,
                    BigDecimal.valueOf(10 + rng.nextInt(40) + rng.nextDouble()),
                    BigDecimal.valueOf(1_000_000_000L * (1 + rng.nextInt(500))),
                    BigDecimal.valueOf(0.005 + rng.nextDouble() * 0.03),
                    BigDecimal.valueOf(0.005 + rng.nextDouble() * 0.08),
                    (long) (rng.nextInt(50000) - 25000),
                    Timestamp.from(Instant.now()));
        }

        String[] fundNames = {
            "TOI Core Equity Fund", "TOI Global Macro Fund", "TOI Quant Alpha Fund",
            "TOI Credit Opportunities", "TOI Multi-Strategy Fund", "TOI Tech Growth Fund",
            "TOI Market Neutral Fund", "TOI Income & Dividend Fund"
        };
        for (int f = 0; f < fundNames.length; f++) {
            String fundId = f == 0 ? "FUND-CORE" : "FUND-" + (f + 1);
            BigDecimal nav = BigDecimal.valueOf(80_000_000L + f * 25_000_000L);
            BigDecimal assets = nav.add(new BigDecimal("4600000.00"));
            jdbc.update(
                    "INSERT INTO portfolio_funds (fund_id, tenant_id, name, nav, total_assets, total_liabilities, shares_outstanding, benchmark, currency) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    fundId, "TENANT-1", fundNames[f],
                    nav, assets, new BigDecimal("4600000.00"), new BigDecimal("1000000.0000"), "SPX", "USD");
        }

        LocalDate today = LocalDate.now();
        for (int i = 14; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            BigDecimal pnl = BigDecimal.valueOf((i % 3 == 0 ? -1 : 1) * (12000 + i * 1500));
            jdbc.update(
                    "INSERT INTO portfolio_daily_snapshots (fund_id, snapshot_date, daily_pnl, realized_pnl, unrealized_pnl, var_99, delta_gamma_var, gross_exposure, margin_used) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    "FUND-CORE", Date.valueOf(d), pnl,
                    pnl.multiply(new BigDecimal("0.4")), pnl.multiply(new BigDecimal("0.6")),
                    new BigDecimal("1420000.00"), new BigDecimal("1385000.00"),
                    new BigDecimal("98500000.00"), new BigDecimal("18400000.00"));
        }

        jdbc.update(
                "INSERT INTO watchlists (tenant_id, name, owner_username, symbols_csv) VALUES (?, ?, ?, ?)",
                "TENANT-1", "Core Tech & Banks", "trader1", "NVDA,AAPL,MSFT,TSLA,JPM");

        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update(
                "INSERT INTO workflow_tickets (ticket_id, tenant_id, title, category, status, priority, assignee, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "TKT-1001", "TENANT-1", "Verify custodian cash break on FUND-CORE", "RECONCILIATION", "OPEN", "HIGH", "ops1", now);
        jdbc.update(
                "INSERT INTO workflow_agreements (agreement_id, tenant_id, counterparty, agreement_type, effective_date, maturity_date, status) VALUES (?, ?, ?, ?, ?, ?, ?)",
                "AGR-2026-01", "TENANT-1", "Goldman Sachs Prime", "ISDA_CSA", Date.valueOf(today.minusYears(1)), Date.valueOf(today.plusYears(2)), "ACTIVE");
        jdbc.update(
                "INSERT INTO workflow_notifications (tenant_id, category, severity, title, message, read_flag, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                "TENANT-1", "MARGIN", "WARN", "Margin utilization at 64%", "Intraday margin utilization increased by 4.2%.", false, now);

        jdbc.update(
                "INSERT INTO research_fundamentals (instrument_id, pe_ratio, market_cap, dividend_yield, short_interest_pct, insider_net_shares, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                "INST-NVDA", new BigDecimal("48.5000"), new BigDecimal("3200000000000.00"),
                new BigDecimal("0.000300"), new BigDecimal("0.012500"), 15000L, now);

        Integer caseCount = jdbc.queryForObject("SELECT COUNT(*) FROM surveillance_cases", Integer.class);
        if (caseCount == null || caseCount == 0) {
            jdbc.update(
                    "INSERT INTO surveillance_cases (case_id, alert_type, rule_version_id, account_id, instrument_id, trader_id, severity, evidence_json, order_replay_json, status, event_time, recorded_time, tenant_id, assignee) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    "CASE-DEMO-1", "INSIDER_DEALING", "RULE-DEMO-1", "ACC-DEMO-1", "NVDA", "trader1", "HIGH", "{\"summary\":\"Cross-account self-trade pattern detected\"}", "[]", "OPEN", now, now, "TENANT-1", "compliance1");
            jdbc.update(
                    "INSERT INTO surveillance_cases (case_id, alert_type, rule_version_id, account_id, instrument_id, trader_id, severity, evidence_json, order_replay_json, status, event_time, recorded_time, tenant_id, assignee) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    "CASE-DEMO-2", "SPOOFING", "RULE-DEMO-2", "ACC-DEMO-1", "AAPL", "trader1", "CRITICAL", "{\"summary\":\"Rapid order-cancel layering near best bid\"}", "[]", "OPEN", Timestamp.from(Instant.now().minusSeconds(300)), now, "TENANT-1", "compliance1");
        }
    }
}
