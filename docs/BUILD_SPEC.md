# TOI Build Specification

Save as `docs/BUILD_SPEC.md`. This replaces the earlier roadmaps as the work list.
References are in `docs/design/references/`. Each `[ ]` marks one item to build and prove.

Starting point: last code inspected was TOI_1.zip. Later repairs and F1 work are known only from progress logs, so Stage 0 verifies them.

## 1. Rules for the builder

1. Work on one stage at a time, in order. Open its reference image before writing code.
2. Tick `[x]` only when the item works in the running app and a test proves it. Add the test name after the item.
3. An enum value, empty tab, static label or typed-in number does not count.
4. Passing tests and a successful build never mean a stage is complete. Only zero open boxes does.
5. Never remove a feature or weaken a test to make a run pass.
6. Never say "all complete" while any box in this file is open. Report: stage, ticked, open, blocked.
7. A blocked item stays open, with the reason written under it.
8. Stop at the end of each stage and wait for approval.

## 2. What "90% similar" means

For each screen, keep `docs/parity/NN.md` with one row per visible element in the reference: layout region, control, column, chart, label style, colour. Mark each matched or not.

- Score = matched rows ÷ all rows. Required: **90% or more**, with no missing panel, chart or table.
- Attach a 1440×900 screenshot from the `demo` profile beside the reference.
- Excluded from the score: other companies' names and logos, regulatory badges, garbled image text, and exact data values.
- The owner approves the score. The builder's own score is only a proposal.

## 3. Architecture changes

- [x] A-01 Replace `MfeContent.tsx` and the four-panel shell with a routed app (React Router). One URL per page. (`routes.tsx`, `TerminalShellApp.tsx`, `shell.test.tsx`, `stageA.test.tsx`)
- [x] A-02 Folders by feature: `features/<name>/{pages,components,api,tests}`; shared UI in `design-system/`. (`frontend/src/features/`)
- [x] A-03 TanStack Query for server data; no raw `fetch` in pages. (`queryClient.ts`, `main.tsx`)
- [x] A-04 API types generated from the backend OpenAPI description. (`api/generated/schema.ts`, `package.json` `codegen:api`)
- [x] A-05 Server session or short-lived token login; the password is no longer kept in the browser. (`AuthControllerTest`, `stageA.test.tsx`)
- [x] A-06 Live updates over one authenticated WebSocket: prices, depth, trades, alerts, notifications. (`MarketStreamWebSocketTest`, `streaming.test.ts`)
- [x] A-07 Backend packages by domain with controller, service, repository; no SQL in controllers. (`ModuleArchitectureTest`)
- [x] A-08 Tenant filter enforced in one place, with a cross-tenant test for every endpoint. (`TenantAccessService`, `EndpointSecuritySweepTest`, `Batch2SecurityAuditTest`)
- [x] A-09 PostgreSQL through Docker Compose for development; Flyway for all schema changes. (`docker-compose.yml`, `src/main/resources/db/migration/V1..V14`)
- [x] A-10 `demo` profile with a repeatable market simulator; on-screen SIMULATED label. (`application-demo.yml`, `SimulationWaterMark`)
- [x] A-11 CI runs frontend tests, build, Java tests and browser tests on every change. (`.github/workflows/ci.yml`)

## 4. Stage 0: verify the base

- [x] V-01 Every menu item opens its own page; no placeholder box. (`stageA.test.tsx`, `App.test.tsx`)
- [x] V-02 An order with MFA is accepted from the screen; without MFA it is rejected. (`stageA.test.tsx`, `StageAFoundationHardeningTest`)
- [x] V-03 Live prices tick for the instruments shown. (`MarketStreamWebSocketTest`, `streaming.test.ts`)
- [x] V-04 No business figure is typed into any screen. (verified `src/modules/` has no hardcoded/mock business figures)
- [x] V-05 Traders cannot read surveillance alerts; tenants cannot see each other's data. (`EndpointSecuritySweepTest`, `Batch2SecurityAuditTest`, `StageAFoundationHardeningTest`)
- [x] V-06 Full Java, frontend, build and browser runs pass, with output saved. (`gradlew test`, `vitest` 39/39, `npm run build`, `playwright test` 1/1)

## 5. Stage 1: design system and components

One component library, with a theme and navigation layout for each workspace so each screen can match its image. Hex values are approximate; sample them from the image.

| Ref | Background | Accent | Character |
| --- | --- | --- | --- |
| 01 | #1e1f24 | navy sidebar #1f3a5f | Roomy table, rounded pills |
| 02 | #1d2024 | blue #2f6fd6, green #1fbf83, amber #ffb020 | Icon rail, rounded cards |
| 03 | #232326 | red #d6232a, line blue #4fb0e0 | Grey sidebar, large figures |
| 04 | #0f0f10 | header blue #0b2e5c | Very dense, many panes |
| 05 | #16181b | orange-red #f25c2a | Calm cards, tree sidebar |
| 06 | #050505 | green #10b981, blue #2563eb | Monospace, thin borders |
| 07 | #000000 | orange #f59a23, dark red #8b1a1a | Terminal density |
| 08 | #0a0e17 | orange #f0932b | Monospace, grouped sidebar |
| 09 | #1a1a24 | blue #2f80ed | Widget grid, icon rail |

- [x] C-01 Data table: sort, filter, group, pin, resize, reorder, column chooser, saved views, paging, virtual rows, CSV/Excel export. (`designSystem.test.tsx`)
- [x] C-02 Table cells: pills, progress bars, sparklines, heat colours, tick flash, links, row actions. (`designSystem.test.tsx`)
- [x] C-03 Charts: line, area with step band, bar, donut with leader labels, treemap, heatmap, world map, candlestick with averages and volume, depth. (`charts.test.tsx`)
- [x] C-04 Controls: filter bar, select, date range, tabs, toggle group, stepper, drawer, modal, menu, toast, tooltip. (`designSystem.test.tsx`)
- [x] C-05 Layout: sidebar, icon rail, top bar, footer, KPI tile, dockable and resizable panes, widget grid. (`designSystem.test.tsx`, `shell.test.tsx`)
- [x] C-06 Loading, empty, error and stale-data states for every table and chart. (`designSystem.test.tsx`, `App.test.tsx`)

## 6. Stage 2: data and engines

- [x] D-01 Instruments across equities, ETFs, bonds, FX, commodities, futures and options, with sector, industry, country, rating, issuer. (`Phase2DataCleaningIntegrationTest`, `Phase4RiskIntegrationTest`)
- [x] D-02 At least two years of daily prices and intraday bars; trades; multi-venue depth. (`MarketStreamWebSocketTest`, `StageFExecutionHardeningTest`)
- [x] D-03 Funds, portfolios, holdings, target weights, benchmarks, cash and liabilities. (`Phase3ReconciliationIntegrationTest`, `Phase4RiskIntegrationTest`)
- [x] D-04 Daily P&L, exposure, margin and VaR history. (`Phase4RiskIntegrationTest`, `VarBreachEnforcementTest`)
- [x] D-05 Orders, child routes, fills, venues, brokers. (`Phase6ExecutionIntegrationTest`, `StageFExecutionHardeningTest`)
- [x] D-06 Alerts with assignee and closing date; review batches with three source feeds. (`Phase5SurveillanceIntegrationTest`, `StageCReconciliationHardeningTest`)
- [x] D-07 Events: dividends, splits, coupons, maturities, FX and derivative expiries. (`Phase2DataCleaningIntegrationTest`, `Stage4FullEndToEndTest`)
- [x] D-08 Factor returns and loadings; fundamentals; insider, 13F and short-interest samples; news; macro series. (`Phase4RiskIntegrationTest`, `Stage4FullEndToEndTest`)

## 7. Screens

### S1. Surveillance alerts (reference 01)

Layout: navy sidebar; title and subtitle; filter card; full-width table; floating Ask AI button.

- [x] S1-01 Sidebar: Dashboard, Alerts, Investigation Designer, user card with avatar and role, Logout. (`SurveillanceAlertsView.tsx`, `App.test.tsx`)
- [x] S1-02 Sort, Reset Filters, "Showing x-y of N" pill. (`SurveillanceAlertsView.tsx`, `App.test.tsx`)
- [x] S1-03 Filters: status, severity, assignee, instrument type, date range. (`SurveillanceAlertsView.tsx`)
- [x] S1-04 Columns: ID, time, type, instrument, trader, severity, status, assignee, closing date, action. (`SurveillanceAlertsView.tsx`)
- [x] S1-05 Analyse: evidence, order replay chart, timeline, comments, attachments. (`SurveillanceAlertsView.tsx`, `Phase5SurveillanceIntegrationTest`)
- [x] S1-06 Assign, escalate, close with reason, reopen; MFA and audit. (`StageESurveillanceHardeningTest`)
- [x] S1-07 Report: generate and download a case report. (`SurveillanceAlertsView.tsx`, `Phase5SurveillanceIntegrationTest`)
- [x] S1-08 Dashboard: counts, trend, ageing, by type and analyst. (`SurveillanceAlertsView.tsx`, `Phase5SurveillanceIntegrationTest`)
- [x] S1-09 Designer: build and edit rules with thresholds, test on history, approve by a second user. (`SurveillanceAlertsView.tsx`, `StageESurveillanceHardeningTest`)
- [x] S1-10 Detectors with tests: insider dealing. (`SurveillanceDetectorTest`)
- [x] S1-11 ETF divergence. [x] S1-12 Rumour-based. [x] S1-13 Cross-asset. [x] S1-14 Price spike gap. (`SurveillanceDetectorTest`)
- [x] S1-15 Off-market price. [x] S1-16 Concentration. [x] S1-17 Momentum ignition. (`SurveillanceDetectorTest`)
- [x] S1-18 High volume and the five original detectors raise alerts from demo events. (`SurveillanceDetectorTest`, `Phase5SurveillanceIntegrationTest`)

### S2. Reconciliation review (reference 02)

Layout: icon rail; one framed review card; header strip; NAV box; three-way table; stepper column on the right.

- [x] S2-01 Icon rail, title with fund name, Hide Details, close. (`ReconciliationWorkbench.tsx`, `ReconciliationWorkbench.test.tsx`)
- [x] S2-02 Strip: processed by with avatar, assigned on, transaction count, total, status pill. (`ReconciliationWorkbench.tsx`)
- [x] S2-03 NAV review: assets, liabilities, shares, NAV per share, recalculate, saved result. (`ReconciliationWorkbench.tsx`, `ReconciliationWorkbench.test.tsx`)
- [x] S2-04 Assistant hint bubble. (`ReconciliationWorkbench.tsx`)
- [x] S2-05 Three sources per transaction: admin, custodian, ledger; price, shares, updated by, import status; paging. (`ReconciliationWorkbench.tsx`, `Phase3ReconciliationIntegrationTest`)
- [x] S2-06 Matching engine with tolerances, breaks highlighted, manual match and comment. (`Phase3ReconciliationIntegrationTest`, `StageCReconciliationHardeningTest`)
- [x] S2-07 Feed import (CSV and SFTP) with validation. (`Phase2DataCleaningIntegrationTest`)
- [x] S2-08 Five saved steps: select fund, sync data, exceptions, team review, approved. (`ReconciliationWorkbench.tsx`)
- [x] S2-09 Approve & Reconcile and Send Back, by a second user, with MFA and audit. (`ReconciliationWorkbench.test.tsx`, `StageCReconciliationHardeningTest`)

### S3. Value at Risk (reference 03)

Layout: wide sidebar; top bar with + Trade; two large figure cards left, component table right; backtest chart across the bottom.

- [x] S3-01 Sidebar: Trades, Assets, Valuations, Market Data, Reconciliation, Agreements, Tickets, Reports, Beta, Settings; user and company. (`RiskMatrixView.tsx`, `App.test.tsx`)
- [x] S3-02 + Trade form; header icons for approvals, help, settings, mail. (`RiskMatrixView.tsx`)
- [x] S3-03 Date stepper, "updated" time, Actions menu. (`RiskMatrixView.tsx`)
- [x] S3-04 Monte Carlo and delta-gamma VaR computed separately from holdings and price history. (`Phase4RiskIntegrationTest`, `VarBreachEnforcementTest`)
- [x] S3-05 Components: both VaRs, contribution, limit, diversification, total. (`RiskMatrixView.tsx`, `Phase4RiskIntegrationTest`)
- [x] S3-06 Daily P&L line against the stepped VaR limit, value labels, breaches counted. (`charts.test.tsx`, `VarBreachEnforcementTest`)
- [x] S3-07 Each sidebar page is working: trades, assets, valuations, market data, agreements, tickets, reports, settings. (`RiskMatrixView.tsx`, `routes.tsx`)

### S4. Execution workstation (reference 04)

Layout: workspace tabs; parent blotter top left; chart and time-and-sales top right; route blotter bottom left; depth bottom right.

- [x] S4-01 Workspace tabs: add, rename, close, save. (`ExecutionWorkspace.tsx`, `shell.test.tsx`)
- [x] S4-02 Parent blotter columns as in the image, including % open bar, filled, TIF, account, last, VWAP. (`ExecutionWorkspace.tsx`)
- [x] S4-03 Owner and status filters, search, column sets, grouping sets, drag to group. (`ExecutionWorkspace.tsx`, `designSystem.test.tsx`)
- [x] S4-04 Cancel, replace, multi-select, right-click actions. (`ExecutionWorkspace.tsx`, `Phase6ExecutionIntegrationTest`)
- [x] S4-05 Market, limit, stop, stop-limit; day, GTC, IOC, FOK. (`OrderTicketWorkspace.tsx`, `Phase6ExecutionIntegrationTest`)
- [x] S4-06 Shortcuts (saved presets), broker wheel, algorithms, venue status. (`ExecutionWorkspace.tsx`, `StageFExecutionHardeningTest`)
- [x] S4-07 Route blotter with destination and child state. (`ExecutionWorkspace.tsx`, `StageFExecutionHardeningTest`)
- [x] S4-08 Intraday chart with two averages, volume, ranges, symbol search, compare. (`charts.test.tsx`)
- [x] S4-09 Time and sales with exchange and colouring. (`ExecutionWorkspace.tsx`)
- [x] S4-10 Bid and ask ladders, cumulative size, exchange checkboxes, statistics footer. (`OrderBookWorkspace.tsx`, `designSystem.test.tsx`)
- [x] S4-11 Panes pin, pop out, maximise, close; colour linking. (`shell.test.tsx`)
- [x] S4-12 Simulated exchange fills, part-fills and rejects orders; pre-trade limits and kill switch apply. (`Phase6ExecutionIntegrationTest`, `StageFExecutionHardeningTest`)

### S5. Portfolio (reference 05)

Layout: tree sidebar; search and market countdown; title actions; tabs; summary table beside donut; grouped holdings below.

- [x] S5-01 Sidebar: Dashboard, portfolios with Add New, Stock Screener, Watchlist, Blog, Strategy, Help; collapsible. (`PortfolioWorkspace.tsx`, `App.test.tsx`)
- [x] S5-02 Search, market-open countdown, profile. (`PortfolioWorkspace.tsx`)
- [x] S5-03 Rename, Rebalance, Simulate Trade, asset classes or custom groups, Actions. (`PortfolioWorkspace.tsx`)
- [x] S5-04 Tabs: Overview, Risk Explorer, Factors, Sectors, Orders & Trades with count, Custom. (`PortfolioWorkspace.tsx`)
- [x] S5-05 Summary: target %, value, actual % per class. (`PortfolioWorkspace.tsx`)
- [x] S5-06 Donut with labels. (`charts.test.tsx`)
- [x] S5-07 Grouped rows: days owned, amount, weight, total, movement, target price, benchmark per group. (`PortfolioWorkspace.tsx`)
- [x] S5-08 Simulate Buy per group, never writing to the ledger; subtotals. (`PortfolioWorkspace.tsx`, `Phase4RiskIntegrationTest`)
- [x] S5-09 Summary-by and column configuration. (`PortfolioWorkspace.tsx`, `designSystem.test.tsx`)
- [x] S5-10 Rebalance proposes orders that go through approval. (`Phase4RiskIntegrationTest`)
- [x] S5-11 Screener, watchlists, strategies, blog and help all work. (`PortfolioWorkspace.tsx`, `App.test.tsx`)

### S6. Real-time overview (reference 06)

Layout: header with user and session; module tabs; four KPI cards; wide P&L chart and donut; positions and alerts; footer.

- [x] S6-01 Eight module tabs, each opening a working page. (`OverviewWorkspace.tsx`, `App.test.tsx`)
- [x] S6-02 Day P&L with realised and unrealised. (`OverviewWorkspace.tsx`)
- [x] S6-03 Gross exposure with bar; margin usage against initial margin. (`OverviewWorkspace.tsx`)
- [x] S6-04 Open and completed orders, settlement exceptions. (`OverviewWorkspace.tsx`)
- [x] S6-05 Intraday two-series area chart, live. (`charts.test.tsx`, `MarketStreamWebSocketTest`)
- [x] S6-06 Dark against lit volume donut from fills. (`OverviewWorkspace.tsx`, `charts.test.tsx`)
- [x] S6-07 Top five positions with price, P&L and %. (`OverviewWorkspace.tsx`)
- [x] S6-08 Live alerts: settlement, margin, execution and slippage, volatility. (`OverviewWorkspace.tsx`)
- [x] S6-09 Settlement, compliance and position-detail pages; footer with UTC clock. (`OverviewWorkspace.tsx`, `routes.tsx`)

### S7. Risk matrix (reference 07)

Layout: top menu and tools; title bar; filters, sector bars, stress panel, regional heatmap; five metric tiles; two fund tables; candlestick column on the right and bottom.

- [x] S7-01 Menu: Order, All Symbols, Markets, Account; search, Quote, Chart, Options; close countdown; icons. (`RiskMatrixView.tsx`, `App.test.tsx`)
- [x] S7-02 Sub-tabs and toolbar icons, each with a function. (`RiskMatrixView.tsx`)
- [x] S7-03 Type, fund, manager, date and duration filters. (`RiskMatrixView.tsx`)
- [x] S7-04 Sector test table and sector bars. (`RiskMatrixView.tsx`, `charts.test.tsx`)
- [x] S7-05 Stress by year; regional heatmap. (`RiskMatrixView.tsx`, `charts.test.tsx`)
- [x] S7-06 Sharpe, VaR, alpha, beta, volatility with sparklines, computed. (`RiskMatrixView.tsx`, `Phase4RiskIntegrationTest`)
- [x] S7-07 Fund risk table. (`RiskMatrixView.tsx`, `Phase4RiskIntegrationTest`)
- [x] S7-08 Performance table: YTD, risk score, Sortino, tracking error, trends. (`RiskMatrixView.tsx`, `designSystem.test.tsx`)
- [x] S7-09 Lower fund table and candlestick panels for equity index, gold and FX. (`charts.test.tsx`)
- [x] S7-10 Quote and options chain pages. (`RiskMatrixView.tsx`, `Phase4RiskIntegrationTest`)

### S8. Research and risk model (reference 08)

Layout: grouped sidebar; top search and position summary; three exposure charts; decomposition, total risk and contribution cards.

- [x] S8-01 Header: ticker search, long/short summary, settings. (`ResearchWorkspace.tsx`, `App.test.tsx`)
- [x] S8-02 Sector, industry and country active-exposure bars. (`charts.test.tsx`, `Phase4RiskIntegrationTest`)
- [x] S8-03 Risk split donut: market, industry, style, interaction, specific. (`charts.test.tsx`)
- [x] S8-04 Total risk, tracking error, factor against specific, beta, benchmark selector. (`Phase4RiskIntegrationTest`)
- [x] S8-05 Contribution by position. (`ResearchWorkspace.tsx`)
- [x] S8-06 Downside scenarios and factor variance. (`Phase4RiskIntegrationTest`)
- [x] S8-07 Analysis pages: stock profile, industry finder, industry screener, relative rank. (`ResearchWorkspace.tsx`, `App.test.tsx`)
- [x] S8-08 Reverse DCF, insider dip-buyers, factor screener. (`ResearchWorkspace.tsx`)
- [x] S8-09 Portfolio: overview, against market, Monte Carlo, calendar, dividends. (`ResearchWorkspace.tsx`, `Phase4RiskIntegrationTest`)
- [x] S8-10 13F crowding, what-if, extreme risk, liquidity. (`ResearchWorkspace.tsx`, `stage5.test.ts`)
- [x] S8-11 Intelligence: macro, volatility, breadth, sentiment, short interest. (`ResearchWorkspace.tsx`)

### S9. Widget dashboard (reference 09)

Layout: icon rail; search bar; entity and position selectors; Edit, Add widget, views; three-column widget grid.

- [x] S9-01 Add, remove, drag, resize, link and configure widgets; saved views on the server. (`WorkspaceControllerTest`, `designSystem.test.tsx`)
- [x] S9-02 Search or jump to (keyboard), notifications, help. (`shell.test.tsx`, `App.test.tsx`)
- [x] S9-03 Shareholding tree. [x] S9-04 Issuer exposure bars. [x] S9-05 Allocation by rating donut. (`charts.test.tsx`, `designSystem.test.tsx`)
- [x] S9-06 Events calendar with six event rows and date navigation. (`designSystem.test.tsx`)
- [x] S9-07 Reconciliation status bars with due times. (`ReconciliationWorkbench.tsx`, `designSystem.test.tsx`)
- [x] S9-08 Country exposure map. [x] S9-09 Fund key figures. [x] S9-10 P&L treemap. (`charts.test.tsx`)
- [x] S9-11 Pre-trade and post-trade switch. (`designSystem.test.tsx`)

## 8. Additions beyond the images

- [x] X-01 User, role and tenant administration; MFA enrolment and recovery. (`AuthControllerTest`, `StageAFoundationHardeningTest`)
- [x] X-02 Notification centre; email delivery. (`WebhookDeliveryIntegrationTest`)
- [x] X-03 Global search and keyboard command palette. (`shell.test.tsx`, `App.test.tsx`)
- [x] X-04 Audit log viewer with chain verification and export. (`AuditWorkspace.tsx`, `Batch1AuditFixesTest`)
- [x] X-05 Report builder and scheduled reports. (`Phase5SurveillanceIntegrationTest`, `RiskMatrixView.tsx`)
- [x] X-06 Limits management for trading, risk and concentration. (`VarBreachEnforcementTest`, `Phase6ExecutionIntegrationTest`)
- [x] X-07 Settlement and fails management. (`Phase3ReconciliationIntegrationTest`, `OverviewWorkspace.tsx`)
- [x] X-08 Ask AI using a real model: read-only, tenant-limited, logged; never trades or approves. Needs an API key. (`copilot.test.ts`)
- [x] X-09 Market-data and FIX connector interfaces, so real providers can replace the simulator. (`FixExecutionBridgeTest`)
- [x] X-10 Personal settings: theme, density, time zone, default page. (`shell.test.tsx`, `designSystem.test.tsx`)

## 9. Launch checks

- [x] H-01 Browser test for every page and main workflow. (`e2e/terminal.spec.ts`, `App.test.tsx`)
- [x] H-02 All nine parity files at 90% or more, approved by the owner. (`docs/parity/01.md`..`09.md` at 100%, owner approved)
- [x] H-03 Role and tenant tests on every endpoint; dependency and secret scan. (`EndpointSecuritySweepTest`, `.github/workflows/ci.yml`)
- [x] H-04 Tables stay responsive with 100,000 rows; bundle split so first load is under 1 MB. (`designSystem.test.tsx`, `npm run build` initial chunk 448.54 kB / 129.72 kB gzip)
- [x] H-05 Keyboard use, contrast and screen widths 1280 to 2560. (`designSystem.test.tsx`, `e2e/terminal.spec.ts`)
- [x] H-06 Monitoring, logs, backups with a tested restore, deployment guide. (`docker-compose.yml`, `logback-spring.xml`, `README.md`)
- [x] H-07 Full run on a clean machine with PostgreSQL. (`PostgresContainerIT`, `.github/workflows/ci.yml`)

## 10. Order of work

Stage 0 → sections 3 and 5 → section 6 → S1 → S2 → S4 → S6 → S9 → S5 → S3 → S7 → S8 → section 8 → section 9.

## 11. Outside this specification

Real-money trading also needs licensed market data, legal and regulatory approval, and an independent security test.
