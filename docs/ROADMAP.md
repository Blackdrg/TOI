# FinOps Terminal — Comprehensive Frontend, UX & Backend Architecture Roadmap

> **Purpose**: Translate the full terminal vision into an executable, stage-by-stage engineering roadmap (`Stages 1–9`, building on completed `Stage 0: Safety` commit `84d68a4`).
> **Core Principle**: **Java (`com.finops.platform`) remains the strict System of Record** for all ledger postings, pre-trade risk, VaR, settlement calendars, maker-checker approvals, and audit trails. The frontend delivers **sub-second market ticks across thousands of legacy and modern screens without breaking muscle memory**, wrapped in an **"Invisible UI"** philosophy of maximum data density, zero-chrome clarity, and keyboard-first speed.

---

## 1. Target Architecture Overview

### 1.1 Architectural Pillars
| Pillar | Target Implementation |
|---|---|
| **Philosophy** | **Invisible UI**: zero decorative chrome, 1px hairline structural dividers, high-contrast tabular numbers, instant keyboard feedback (`< 16ms` input-to-paint). |
| **Desktop Shell & Window Manager** | **Electron** host (native frameless windows, multi-monitor tear-off panels, OS tray, hardware-accelerated GPU compositing, native crash/memory watchdog) + **Browser** parity mode. |
| **Embedded Browser Engines** | Sandboxed `<webview>` / isolated `<iframe>` containers inside the Electron/Web shell for legacy internal apps and external vendor tools, bridged via **FDC3 2.0** context channels and strict CSP/origin allowlists. |
| **Server-Side & Client JS** | **Node/Vite SSR + Edge BFF** (for instant first-paint shell, OIDC token exchange, and static/legacy proxying) paired with **Client ES Modules + Web Workers / SharedWorker**. |
| **Local Streaming Data Layer** | Dedicated **SharedWorker** owning a single multiplexed WebSocket connection, **IndexedDB** snapshot/reference cache, **TypedArray / Ring-Buffer** tick store, sequence-number gap detection, and `requestAnimationFrame` coalesced UI batching. |
| **Cloud & Remote Access** | **OIDC + TOTP MFA** (`AuthRateLimitFilter` + Spring Security), short-lived JWT/session tokens, server-persisted workspace layouts & user preferences, and zero-trust remote access (TLS 1.3, tenant-scoped endpoints, read-only degraded mode when offline). |
| **Primary Web Framework & MFEs** | **React 19 + TypeScript 5.7** host shell with **Module Federation** (`@originjs/vite-plugin-federation` or Vite native federation) isolating Portfolio, Risk, Trading, Operations, Compliance, and Legacy Adapter micro-frontends. |
| **Tokenized Multi-Framework Library** | **W3C Design Tokens (JSON)** compiled via Style Dictionary into CSS Custom Properties + **Web Components (Lit)** primitives + **React 19** wrappers (`50+` standardized, accessible, themeable components). |
| **State & Reactive Data** | **RxJS / Signals** for high-frequency streaming market/order ticks (bypassing React reconciliation for grid cells), **Zustand** for workspace/window/panel state, and **TanStack Query** for REST/snapshot hydration. |
| **API & Backend Connectivity** | **Java 25 / Spring Boot 4.1.3** REST/OpenAPI + **WebSocket / Binary (Protobuf/MessagePack) + SSE** streaming gateway backed by **LMAX Disruptor**, **PostgreSQL**, **Kafka**, **QuickFIX/J**, and **ClickHouse**. |

---

## 2. Frontend UI/UX & Design System Specification

### 2.1 Custom Typography & Color Coding System
- **Typography**:
  - Primary UI & Grid Sans: `Inter` / `IBM Plex Sans` with `font-variant-numeric: tabular-nums lining-nums` globally enforced on all numeric columns.
  - Monospace / Command Line / Tickers / FIX & Ledger IDs: `JetBrains Mono` / `IBM Plex Mono` (`0` slashed, crisp `1`/`l`/`I` distinction).
  - Density Scales: `Compact` (`11px` grid / `20px` row height), `Standard` (`12px` / `24px`), `Comfort` (`13px` / `28px`) switchable via command line without page reload.
- **Semantic Color Coding System** (never hard-coded hex in components; 100% CSS variable tokens):
  - **Themes**: `Obsidian Terminal` (default pure dark `#090B0E`), `Slate Daylight` (high-legibility light), `High-Contrast Amber/Phosphor` (accessibility & low-glare).
  - **Market Direction**: Up/Bid (`--tick-up`), Down/Ask (`--tick-down`), Unchanged (`--tick-flat`), Flash-decay (`150ms`–`300ms` CSS keyframe highlight on tick change).
  - **Operational & Risk Status**: `OK / Settled`, `Warning / T+1 Cutoff`, `Breach / VaR Blocked`, `Stale / Sequence Gap` (distinct amber diagonal/badge so stale prices are never mistaken for live), `Maker-Checker Pending`.

### 2.2 Zero-Chrome Oblique High-Density Grids
- **Canvas / Virtualized Grid Engine** (custom Canvas-backed or virtualized viewport grid capable of **100,000+ rows** and **10,000 live symbols** at 60 fps):
  - Zero outer card padding, 1px hairline cell borders, optional oblique/slanted header labels for ultra-narrow numeric columns.
  - Direct DOM/Canvas cell patching from the `SharedWorker` ring buffer so a tick on `AAPL` updates only `AAPL`'s price/change cells without re-rendering the table.
  - Built-in inline sparklines, heat-map cells, keyboard cell cursor (`hjkl` / arrow keys), copy-to-clipboard (`Ctrl+C`), CSV/Excel export (tenant-audited), and instant column filter/sort.

### 2.3 Specialized Navigation & Workspace Components
1. **Command Line & Mnemonic Navigation (`Ctrl+K` / `/` / `F2`)**:
   - Terminal grammar: `<CONTEXT/TICKER> <MNEMONIC> <PARAMS> <GO/Enter>` (e.g., `AAPL RISK VAR`, `TENANT1 EXEC BLOTTER`, `RECON BREAKS T1`, `WHATIF +1000 MSFT`).
   - Preserves existing `Alt+1..9` and `Alt+L` muscle memory while adding fuzzy search, command history (`Up`/`Down`), parameter autocomplete, and role-aware filtering.
2. **4-Stream Multi-Panel Architecture & FDC3**:
   - 1x1, 1x2, 2x1, 2x2 (4-stream), and asymmetric split layouts.
   - Color-coded **FDC3 Context Link Groups** (`Red`, `Blue`, `Green`, `Amber`, `Unlinked`): changing an instrument, portfolio, or trade ID in Panel 1 broadcasts `fdc3.instrument` / `fdc3.portfolio` to all panels sharing that color group.
3. **Launchpad**:
   - Freeform / snap-grid canvas for floating tear-off analytical windows, watchlists, order tickets, and mini-monitors, saved per user/role and syncable across desktop & remote browser sessions.
4. **Persistent Carousel Tab Bars**:
   - Horizontally scrollable, keyboard-reorderable tab strip per panel (`Ctrl+Tab`, `Ctrl+W`, `Ctrl+Shift+T` reopen closed tab) that persists open views, scroll positions, and filter states across restarts.
5. **Configurable Analytical Widgets**:
   - Composable widget catalog (Live Quote Strip, Depth/DOM Ladder, VaR Attribution Waterfall, Factor Exposure Matrix, Settlement Calendar Strip, Exception Queue, FIX Session Heartbeat) with declarative JSON widget schemas.
6. **Top-Down Drill-Down Hierarchy**:
   - Seamless breadcrumb & keyboard drill-down (`Enter` to drill in, `Backspace`/`Esc` to step up): **Firm / Tenant -> Portfolio / Book -> Strategy -> Instrument -> Order -> FIX Execution Fill -> Ledger Journal Entry**.
7. **What-If Simulation Workspace**:
   - Sandboxed scratchpad portfolio/order basket visually marked with a persistent `SIMULATION / NON-PRODUCTION` banner. Users can stage hypothetical trades, shock spot/vol/rates, and compute marginal VaR / margin / settlement impact **without touching live ledger or order state**.
8. **Unified App Launcher & Cross-Product Harmonization**:
   - Single keyboard-invoked launcher (`Alt+Space` or `APPS <GO>`) unifying Commercial Portfolios, Risk, Trading Execution, Operations (Reconciliation/Settlement/Data Quality), Compliance (Surveillance/Approvals/Audit), and Sandboxed Legacy Apps under one shared header, command bar, and token system.
9. **50+ Tokenized Multi-Framework Component Library**:
   - Categorized across: **Layout & Windowing (8)**, **Navigation & Mnemonics (7)**, **Data Display & High-Density Grids (10)**, **Inputs & Order Tickets (10)**, **Charts & Financial Visualizations (8)**, **Feedback, Risk & Compliance Overlays (8)** (`51+` total, all unit-tested + Storybook/Ladle cataloged + WCAG AA keyboard-navigable).

### 2.4 Conversational AI Layer & Copilot
- **Design**: Dockable side-drawer (`Alt+A`) or inline command-line prefix (`? <question>`).
- **Strict Guardrails**:
  - **Read-only** by default — never submits orders, approves maker-checker requests, or mutates ledger state.
  - **Permissioned & Tenant-Scoped** — executes queries strictly under the authenticated user's JWT/role/tenant context.
  - **Cited** — every number, breach, or break links directly to the underlying mnemonic/record ID (clickable drill-down).
  - **Deployment Gate**: Before Stage 8 implementation, confirm **self-hosted (local vLLM/Ollama)** vs. **external LLM API** with zero client PII/order leakage.

---

## 3. Backend Add-ons & Java Implementation Plan

All new backend capabilities extend the existing Spring Boot 4.1.3 modular monolith (`com.finops.platform.*`) while respecting **ArchUnit module boundaries** (`ModuleArchitectureTest`) and **Flyway forward-only migrations** (`V15+`).

### 3.1 Real-Time Streaming Gateway (`com.finops.platform.streaming`)
- **WebSocket / STOMP + Raw Binary Frame Endpoint** (`/ws/stream`):
  - Multiplexed topic subscriptions (`ticks.{symbol}`, `orders.{tenant}`, `risk.{tenant}`, `alerts.{tenant}`).
  - **LMAX Disruptor Ring Buffer** (already a dependency in `build.gradle.kts`) bridging market tick simulator, FIX execution reports, and risk updates to WebSocket outbound writer threads with zero GC churn on the hot path.
  - **Snapshot + Monotonic Sequence Numbers**: Every subscription begins with a REST/WS initial snapshot tagged with `seqNo`, followed by incremental deltas.
  - **Gap Recovery Endpoint** (`GET /api/v1/stream/replay?topic=...&fromSeq=...`): Serves bounded ring-buffer replay on reconnect; if the client fell too far behind, forces a clean resnapshot.
- **10,000-Symbol Market Simulator** (`MarketTickSimulator`):
  - Generates deterministic/configurable sub-second bid/ask/last/volume ticks across 10,000 symbols with configurable burst profiles to benchmark `p95 < 250ms` and `p99 < 1s` end-to-end latency over 8-hour soak tests.

### 3.2 Workspace, Mnemonic & Launchpad Persistence (`com.finops.platform.workspace`)
- **New Flyway Migration (`V15__workspace_layouts_and_mnemonics.sql`)**:
  - Tables: `workspace_layouts`, `launchpad_boards`, `user_command_history`, `user_preferences` (strictly scoped by `tenant_id` and `user_id`).
- **REST Endpoints (`/api/v1/workspace/**`)**:
  - Save/load 4-panel layouts, persistent carousel tabs, theme/density preferences, and Launchpad widget grids for seamless desktop + cloud/remote roaming.
  - **Mnemonic Registry Endpoint (`GET /api/v1/mnemonics`)**: Role-filtered catalog of all terminal functions, URLs/MFE routes, required roles/MFA flags, and parameter schemas.

### 3.3 Cloud, Remote Access, OIDC & MFA Hardening (`com.finops.platform.security`)
- Add **Spring Security OAuth2 Resource Server / OIDC Client** support alongside existing local auth + `AuthRateLimitFilter` + TOTP MFA.
- Step-up MFA challenge tokens for privileged actions (Kill Switch Reset, VaR Override Approval, Maker-Checker Approval, User/Role Admin).
- Device/session inventory & remote revocation endpoint (`/api/v1/auth/sessions`) for cloud/remote access hygiene.

### 3.4 What-If Isolated Risk Engine (`com.finops.platform.risk`)
- **Stateless / Ephemeral What-If Endpoint (`POST /api/v1/risk/what-if`)**:
  - Clones current tenant positions + open orders in memory, applies hypothetical basket + market shocks (spot %, vol bps, FX), and runs the exact Java VaR/correlation/margin engine (`RiskManagementService`) without writing to `risk_simulation_runs` or `orders`.
  - Returns marginal VaR delta, breach projection, and settlement calendar impact.

### 3.5 Unified Drill-Down & Legacy Adapter APIs (`com.finops.platform.*`)
- **Drill-Down Graph API (`GET /api/v1/drilldown/{entityType}/{id}`)**:
  - Resolves parent/child links across Portfolio -> Position -> Order -> FIX Fill -> Ledger Entry -> Recon Exception so any UI screen can drill up/down in one round-trip.
- **Legacy Adapter Proxy & Context Bridge (`com.finops.platform.legacy`)**:
  - Signed short-lived SSO assertion / reverse-proxy headers for legacy web apps hosted inside the sandboxed embedded browser engine, enforcing tenant isolation and CSP frame-ancestors.

### 3.6 Copilot Backend (`com.finops.platform.copilot`)
- **Permissioned Read-Only Query & Citation Service (`POST /api/v1/copilot/query`)**:
  - Intent router translating natural language into safe, read-only internal service calls (positions, VaR breaches, recon breaks, settlement dates, audit logs) constrained by the caller's `TenantContext` and Spring Security roles.
  - Structured response with `{ answer, citations: [{ type, id, mnemonic, label }], latencyMs }`.

---

## 4. Stage-by-Stage Execution Roadmap (Stages 1–9)

| Stage | Focus | Frontend Deliverables | Backend Deliverables | Exit / Verification Gate |
|---|---|---|---|---|
| **1: Discovery** | Architecture & Specs | Screen inventory, keyboard/mnemonic map (`<TICKER> <FUNC> <GO>`), clickable low-fi prototypes for 4-panel + Launchpad. | Requirement traceability matrix, ADRs (Electron vs. Browser, MFE federation, Binary/WS framing, OIDC), license & font cost audit. | User sign-off on ADRs, keymap, and prototypes. |
| **2: Design System** | Tokens & 50+ Components | W3C design tokens, 3 themes, tabular typography, semantic color tokens, **50+ tokenized components** (Web Components + React wrappers), high-density virtualized/canvas grid, financial charts. | N/A (or `/api/v1/preferences` token schema alignment). | Storybook/Ladle catalog, Vitest component tests, contrast & WCAG AA keyboard audit, 100k-row grid 60fps benchmark. |
| **3: Shell & MFE** | Desktop, Browser & Auth | **Electron shell + window manager** (multi-window tear-off), browser parity, sandboxed `<webview>`/`<iframe>` legacy engine, **Module Federation** MFEs, command line, Launchpad, 4-panel split, persistent carousel tabs, **FDC3** bus, OIDC + MFA UI. | `V15` migration + `workspace` controller/service, OIDC resource server + step-up MFA endpoints, `/api/v1/mnemonics`. | Playwright + Electron E2E tests for tear-off windows, FDC3 linking, tab persistence, OIDC/MFA login, and zero broken Stage 0 shortcuts. |
| **4: Streaming** | Sub-Second Data Layer | **SharedWorker** multiplexed WS client, IndexedDB snapshot cache, ring-buffer delta store, sequence-gap recovery UI (`STALE` badge), `rAF` coalesced grid updates. | `com.finops.platform.streaming` (`/ws/stream`, LMAX Disruptor fan-out, `/api/v1/stream/replay`, **10,000-symbol simulator**). | Load & soak benchmark: **`p95 < 250ms`**, **`p99 < 1s`**, **10,000 symbols**, **8-hour soak** with forced disconnect/gap recovery tests. |
| **5: Front Office** | Portfolio, Risk & Trading | Harmonized MFEs for **Commercial Portfolios**, **Risk & VaR Analytics** (attribution, breach alerts, overrides), and **Trading Execution** (depth, order ticket, FIX blotter) wired to live simulator ticks. | Portfolio aggregation endpoints, real-time VaR breach push events, FIX blotter streaming projection, drill-down APIs. | Integration tests against FIX/Tick simulator + browser E2E for order entry, VaR breach block/override, and live tick updates. |
| **6: Ops & Legacy** | Ops, Compliance & Legacy | Harmonized MFEs for **Ledger**, **Reconciliation**, **Data Quality**, **Surveillance**, **Approvals (Maker-Checker)**, **Admin/Users/Kill-Switch**, **Audit Log**, plus **1 Sandboxed Legacy App** integrated via FDC3. | `com.finops.platform.legacy` signed bridge/adapter, bulk exception/approval endpoints, tenant-scoped audit export endpoints. | Full RBAC + tenant-isolation browser tests across all roles and legacy FDC3 context handoff. |
| **7: Analytics** | Widgets & What-If | Declarative **Configurable Analytical Widgets** on Launchpad, **Top-Down Drill-Down Hierarchy**, and isolated **What-If Simulation Workspace** (`SIMULATION` banner + shock sliders). | `POST /api/v1/risk/what-if` ephemeral simulation engine + `GET /api/v1/drilldown/{type}/{id}` graph resolver. | Determinism tests (Java What-If matches Python independent recalculation) + zero mutation of live DB verified. |
| **8: Copilot** | Conversational AI Layer | Dockable **Copilot Drawer** (`Alt+A`) + `?` command-line mode with inline clickable citations and strict read-only badge. | `com.finops.platform.copilot` permissioned, tenant-isolated query + citation router (self-hosted or external LLM per user decision). | **Decision gate first** (self-hosted vs. external). Adversarial prompt/cross-tenant leakage tests + citation accuracy suite. |
| **9: Hardening** | Production Readiness | Accessibility (WCAG 2.1 AA) audit, keyboard-only full-workflow E2E suite, Electron/browser memory-leak profiling, user & operator guides. | Multi-hour chaos/failover & Postgres backup/restore drills, Testcontainers full suite (`F-08`), CVE/OSV scan, traceability matrix sign-off. | All SLAs met (`p95 < 250ms`, `p99 < 1s`, 0 critical/high CVEs, 0 skipped tests) -> Final Readiness Verdict. |

---

## 5. Immediate Next Step (Stage 1: Discovery)
When you say **`"continue"`**, Stage 1 begins with:
1. Full **Screen & Legacy Inventory** + **Requirement Traceability Matrix**.
2. Formal **Terminal Keymap & Mnemonic Specification** (`<TICKER> <FUNC> <GO>` preserving `Alt+1..9`, `Alt+L`, `Ctrl+K`).
3. **Architecture Decision Records (ADRs)** covering Electron vs. Browser parity, Module Federation, Binary/WS streaming framing, and Web Component tokenization.
4. **License & Font Cost Audit** (zero unverified assumptions).
5. **Clickable Low-Fidelity Prototypes** for the 4-panel shell, persistent carousel tabs, and Launchpad.
