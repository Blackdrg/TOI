# TOI Institutional Terminal — Reference UI Specification

**Target Viewport:** `1440x900` (desktop institutional terminal), with responsive breakpoints at `<= 1280px` and `<= 960px`.
**Theme:** Graphite institutional dark (`#0B0D10` canvas, `#12161C` panel surface, `#1A2029` elevated surface, `#262F3D` hairline borders, `#E6EDF3` primary text, `#8B949E` secondary text, `#2F81F7` accent, `#2EA043` bid/positive, `#F85149` ask/negative, `#D29922` warning).
**Typography:** `Inter` for UI labels/headers, `JetBrains Mono` (`font-variant-numeric: tabular-nums`) for prices, quantities, timestamps, IDs, and PnL.

## Panel Hierarchy & Shell Layout
1. **Global Top Bar (40px):** Brand mark, command/mnemonic input (`<TICKER> <MNEMONIC>`), layout switcher (`2x2`, `1x2`, `1x1`), workspace tabs, theme/density toggles, user identity & sign-out.
2. **Workspace Grid:** Resizable split-pane / grid panels with panel header (mnemonic badge, ticker context, FDC3 color channel selector, maximize/close controls).
3. **Global Status Strip (24px):** WebSocket stream state (`CONNECTED` / `RECONNECTING` / `DISCONNECTED`), data age, latency (ms), kill-switch status, and active tenant/user.

## Visual Acceptance Matrix (14 Active Modules)
| Mnemonic | Component | Primary Workspace Composition |
| :--- | :--- | :--- |
| `EXECUTION` | `ExecutionWorkspace` | Multi-panel order blotter, filter bar, order detail drawer, fills table, cancel/replace & kill switch |
| `BOOK` | `OrderBookWorkspace` | Real-time L2 bid/ask ladder with actual sizes, spread/mid KPIs, venue & stale-data indicator |
| `ORDER` | `OrderTicketWorkspace` | Full institutional order ticket (account, instrument, side, qty, limit/decision price, strategy, venue, server MFA) |
| `RISK` / `RISK_OPS` | `RiskMatrixView` | Live tenant portfolio risk matrix, VaR, Greeks, stress scenarios, what-if |
| `RECONCILIATION` | `ReconciliationWorkbench` | Exception queue with row selection, external match detail, Operations Team Review & maker-checker stepper |
| `APPROVALS` | `ApprovalsWorkspace` | Pending approvals queue, maker/checker decision drawer, MFA step-up, audit history |
| `PORT` | `PortfolioWorkspace` | Portfolio summary KPIs, holdings grid, live valuation, exposure & P&L |
| `LEDGER` | `LedgerWorkspace` | Bitemporal ledger positions & journal entries with drill-down |
| `SURVEILLANCE` | `SurveillanceAlertsView` | Alert queue, case investigation, evidence, decision workflow & regulatory reporting |
| `DATAQUALITY` | `DataQualityWorkspace` | Ingestion status, validation, conflict queue with one-click resolution & lineage |
| `AUDIT` | `AuditWorkspace` | Searchable immutable event history, hash-chain verification & kill-switch audit |
| `QUANT` | `QuantAnalyticsDashboard` | Quantitative analytics, attribution, IV surface & explicit demo-data badge when offline |
| `NOTEBOOK` | `NotebookPane` | Interactive research notebook with persistence |
| `OVERVIEW` | `OverviewWorkspace` | Tenant-scoped operational dashboard (orders, positions, exceptions, alerts, stream health) |
