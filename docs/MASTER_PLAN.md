# Master Plan — FinOps Institutional Terminal

**Project**: `c:\Users\mehta\Desktop\TOI`  
**Goal**: Turn this into one keyboard-first terminal for portfolio, risk, trading, operations and compliance. Java is the system of record.

## Rules
- No deployment, live feeds, brokers or real client data.
- Never invent market rules, rates, holidays, keys or results.
- Keep existing commands and layouts working.
- Write failing tests first; never weaken or skip one.
- Add new migrations only.
- Commit working steps.
- Do not trust earlier reports.
- Track progress in `docs/PROGRESS.md`.

## Stages
- **Stage 0 — Safety**: Recheck `AUDIT_REPORT.md` F-01 to F-15 and fix what is open: UK/EU T+1 from `2027-10-11`, VaR over independent open-order fills, FIX `ExecID` scope, tenant isolation, per-tenant kill switch, security gaps. Run all container tests. Record current screens and shortcuts in browser tests.
- **Stage 1 — Discovery**: Screen inventory, requirement matrix, keymap, architecture decisions, licence costs, clickable prototypes.
- **Stage 2 — Design system**: Tokens, themes, typography, colour code, 50+ tested components, high-density grid and charts.
- **Stage 3 — Shell**: Electron and browser, window manager, sandboxed legacy views, micro frontends, command line, mnemonics, launchpad, app launcher, four panels, carousel tabs, FDC3, OIDC and MFA.
- **Stage 4 — Streaming**: Java gateway with simulator, snapshots and sequencing, SharedWorker data layer, gap recovery. p95 under 250 ms, p99 under 1 s, 10,000 symbols, 8 hours.
- **Stage 5 — Portfolio, risk and trading screens** with their APIs, against the simulator.
- **Stage 6 — Operations, compliance, admin screens** and one legacy adapter.
- **Stage 7 — Configurable widgets**, drill-down, isolated what-if workspace.
- **Stage 8 — Conversational layer and copilot**: read-only, permissioned, cited, optional. Ask self-hosted or external first.
- **Stage 9 — Hardening**: Load, failover, restore, accessibility and security tests, requirement traceability, user guides, readiness verdicts.
