# Stage 1: Architecture Decision Records (ADRs)

## ADR-001: Electron Desktop Shell + Full Browser Parity
- **Context**: Traders and ops teams need multi-monitor tear-off windows, native frameless density, and hardware-accelerated rendering, while remote/cloud users need browser access with zero install.
- **Decision**: Build a thin **Electron** shell (`desktop/`) wrapping the same **React 19 + Vite** web bundle (`frontend/`), abstracting window tear-off (`window.open` fallback in browser vs. `BrowserWindow` + IPC in Electron) behind a `ShellBridge` interface.
- **Consequences**: Single UI codebase; zero feature drift between desktop and cloud browser.

## ADR-002: Module Federation Micro-Frontends + Sandboxed Legacy Views
- **Context**: Portfolio, Risk, Trading, Operations, and Compliance must evolve independently, and legacy internal web apps must run inside the terminal without breaking muscle memory or leaking credentials.
- **Decision**: Use **Vite Module Federation** for modern MFEs (`mfe-portfolio`, `mfe-risk`, `mfe-trading`, `mfe-operations`, `mfe-compliance`, `mfe-analytics`) and **sandboxed `<webview>` (Electron) / `<iframe>` (Browser)** with strict CSP and **FDC3 2.0** message bridging for legacy views.
- **Consequences**: Independent MFE deployments; legacy apps participate in FDC3 ticker/portfolio linking without direct DOM/cookie access.

## ADR-003: Tokenized Multi-Framework Component Library (W3C Tokens + Lit + React 19)
- **Context**: Modern React MFEs and legacy/embedded views must share identical typography, semantic colors, and density rules ("Invisible UI").
- **Decision**: Author **W3C Design Tokens** (JSON) compiled via Style Dictionary into CSS Custom Properties, implement 50+ core primitives as **Lit Web Components** (`<fin-grid>`, `<fin-ticker>`, `<fin-tab-carousel>`, `<fin-badge>`), and expose thin **React 19** wrappers.
- **Consequences**: Consistent 1px hairline density and semantic risk colors across any framework.

## ADR-004: Local Streaming Data Layer (SharedWorker + IndexedDB + LMAX Disruptor)
- **Context**: Sub-second ticks across 10,000 symbols across multiple panels/tabs cannot open N WebSockets or trigger React tree re-renders per tick.
- **Decision**:
  1. Backend `com.finops.platform.streaming` uses **LMAX Disruptor** to fan out sequenced ticks/fills/alerts over a single multiplexed **WebSocket** (`/ws/stream`) with `/api/v1/stream/replay` gap recovery.
  2. Frontend **SharedWorker** owns the WebSocket, caches snapshots in **IndexedDB**, writes deltas into a **TypedArray ring buffer**, and coalesces UI updates via `requestAnimationFrame` directly to Canvas/DOM cells.
- **Consequences**: Deterministic `p95 < 250ms` / `p99 < 1s` latency, explicit `STALE` gap indicators, and zero duplicate WS connections across tabs/panels.

## ADR-005: Zero-Trust Cloud & Remote Access (OIDC + Step-Up MFA)
- **Context**: Remote terminal access requires strong authentication, tenant isolation, and roaming layouts.
- **Decision**: Support **OIDC** + existing **TOTP MFA** (`AuthRateLimitFilter` + `UserController`), step-up MFA challenges for privileged actions (Kill Switch Reset, VaR Override, Maker-Checker Approval), and server-side persistence of 4-panel/Launchpad layouts (`V15` migration) scoped by `tenant_id` and `user_id`.
- **Consequences**: Seamless roaming between office desktop and remote browser with fail-closed tenant isolation.
