# Stage 1: Screen Inventory, Requirement Matrix & Licence Cost Audit

## 1. Screen Inventory (Current Baseline + Target Terminal)

### 1.1 Existing Screens (`frontend/src/App.tsx`, verified in Stage 0)
| # | Module ID | Shortcut | Primary Purpose | Current Status | Target MFE (Stage 3–6) |
|---|---|---|---|---|---|
| 0 | `login` | — | Basic / session login | Present | `shell-auth` (OIDC + MFA UI) |
| 1 | `overview` | `Alt+1` | Multi-panel summary, quick status, FDC3 context | Present | `mfe-portfolio` |
| 2 | `ledger` | `Alt+2` | Trade booking, cancel/amend, PnL, FX convert, position replay | Present | `mfe-operations` |
| 3 | `dataquality` | `Alt+3` | SFTP/JSON ingest, price lookup, conflict resolution, symbol change | Present | `mfe-operations` |
| 4 | `reconciliation` | `Alt+4` | Confirmations, recon run, open exceptions, position/cash recon | Present | `mfe-operations` |
| 5 | `risk` | `Alt+5` | Exposure, VaR, stress, options pricing/IV, backtest, overrides | Present | `mfe-risk` |
| 6 | `surveillance` | `Alt+6` | Rules, rule approval, events, scan, case decisions, reg reports | Present | `mfe-compliance` |
| 7 | `execution` | `Alt+7` | Orders, fills, cancel/replace, kill switch, Almgren-Chriss | Present | `mfe-trading` |
| 8 | `approvals` | `Alt+8` | Maker-checker approval queue & decisions | Present | `mfe-compliance` |
| 9 | `notebook` | `Alt+9` | Analytical scratchpad (`NotebookPane`) | Present | `mfe-analytics` |

### 1.2 Target New Screens & Workspaces (Stages 3–8)
| Screen / Surface | Mnemonic | Shortcut | Purpose | Target Stage |
|---|---|---|---|---|
| **Launchpad** | `LPAD <GO>` | `Alt+L` / `Alt+0` | Freeform / snap-grid tear-off analytical workspace | Stage 3 |
| **App Launcher** | `APPS <GO>` | `Alt+Space` | Unified launcher across MFEs & legacy views | Stage 3 |
| **What-If Workspace** | `WHATIF <GO>` | `Alt+W` | Isolated simulation basket, shock sliders, marginal VaR | Stage 7 |
| **Legacy Adapter View** | `LEGACY <GO>` | — | Sandboxed `<webview>` / `<iframe>` with FDC3 bridge | Stage 6 |
| **Users, MFA & Audit** | `ADMIN <GO>` | — | User creation, MFA enroll/reset, sessions, audit chain verify | Stage 6 |
| **Copilot Drawer** | `? <query>` | `Alt+A` | Read-only, cited, tenant-scoped conversational AI | Stage 8 |

---

## 2. Requirement Traceability Matrix

| Domain / Req | Backend Controller & Endpoints | Flyway / Persistence | Target MFE & Screen | Authorised Roles | Verification Test |
|---|---|---|---|---|---|
| **Ledger & Positions** | `TradeController` (`/api/v1/trades`, `/{id}/cancel`, `/{id}/amend`, `/{id}`, `/pnl`, `/fx/convert`, `/positions/replay`) | `V1`–`V14` (`trades`, `ledger_entries`) | `mfe-operations` (`ledger`) | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `RISK_OFFICER`, `ADMIN` | `Batch1AuditFixesTest`, `RestartPersistenceTest` |
| **Data Quality** | `DataQualityController` (`/api/v1/data-quality/ingest-sftp`, `/ingest`, `/prices/{id}`, `/conflicts/open`, `/conflicts/{id}/resolve`, `/identifiers/symbol-change`) | `price_ticks`, `data_conflicts` | `mfe-operations` (`dataquality`) | `OPS_MAKER`, `OPS_CHECKER`, `ADMIN` | `Batch2SecurityAuditTest` (`f15_...`) |
| **Reconciliation & T+1** | `ReconciliationController` (`/api/v1/reconciliation/confirmations`, `/run`, `/exceptions/open`, `/exceptions/{id}/decide`, `/positions/reconcile`, `/cash/reconcile`, `/fail-model/train`) | `external_confirmations`, `recon_exceptions` | `mfe-operations` (`reconciliation`) | `OPS_MAKER`, `OPS_CHECKER`, `ADMIN` | `SettlementDateCalculatorTest`, `Phase3ReconciliationIntegrationTest` |
| **Risk, VaR & What-If** | `RiskController` (`/api/v1/risk/exposure`, `/var`, `/stress`, `/options/price`, `/options/implied-vol`, `/backtest`, `/overrides/request`, `/overrides/{id}/approve`; + Stage 7 `/what-if`) | `risk_simulation_runs`, `var_overrides` | `mfe-risk` (`risk`, `WHATIF`) | `RISK_OFFICER`, `TRADER` (read), `ADMIN` | `VarBreachEnforcementTest`, `independent_recalculation.py` |
| **Surveillance & Reg** | `SurveillanceController` (`/api/v1/surveillance/rules`, `/rules/{id}/approve`, `/events`, `/scan`, `/cases/{id}/decide`, `/metrics`, `/reports`) | `surveillance_rules`, `surveillance_cases` | `mfe-compliance` (`surveillance`) | `COMPLIANCE_OFFICER`, `ADMIN` | `Batch1AuditFixesTest` |
| **Execution & Kill Switch** | `ExecutionController` (`/api/v1/execution/orders`, `/{id}/fills`, `/{id}/cancel`, `/{id}/replace`, `/kill-switch/activate`, `/kill-switch/reset`, `/kill-switch/status`, `/schedule/almgren-chriss`) | `orders`, `execution_fills`, `tenant_kill_switches` | `mfe-trading` (`execution`) | `TRADER`, `RISK_OFFICER`, `OPS_CHECKER`, `ADMIN` | `Phase6ExecutionIntegrationTest`, `Batch1AuditFixesTest` |
| **Maker-Checker** | `ApprovalController` (`/api/v1/approvals`, `/{id}/decide`) | `approval_requests` | `mfe-compliance` (`approvals`) | `OPS_CHECKER`, `RISK_OFFICER`, `ADMIN` | `FollowUpAuditHardeningTest` |
| **Security, Users & Audit** | `UserController` (`/api/v1/users`, `/{u}/mfa/enroll`, `/{u}/mfa/verify`), `AuditController` (`/api/v1/audit`, `/verify`) | `users`, `audit_events` | `shell-auth`, `mfe-compliance` (`ADMIN`) | `ADMIN`, `COMPLIANCE_OFFICER` | `Batch2SecurityAuditTest` (`f10_...`) |
| **Workspace & Streaming (New)** | Stage 3 `WorkspaceController` (`/api/v1/workspace/**`, `/mnemonics`); Stage 4 `/ws/stream`, `/api/v1/stream/replay` | `V15__workspace_layouts_and_mnemonics.sql`, Disruptor ring buffer | `shell`, `SharedWorker`, all MFEs | All authenticated (tenant-scoped) | Stage 3 E2E + Stage 4 8h soak (`p95 < 250ms`, `p99 < 1s`) |

---

## 3. Licence & Font Cost Audit

### 3.1 Existing Dependencies (Verified in `build.gradle.kts` & `frontend/package.json`)
| Component | Version | Licence | Cost | Notes |
|---|---|---|---|---|
| Spring Boot / Spring Framework / Spring Security / Flyway | 4.1.3 / 10.x | Apache-2.0 | \$0 | OSS |
| PostgreSQL JDBC / H2 | Runtime / Test | BSD-2-Clause / MPL-2.0 or EPL-1.0 | \$0 | OSS |
| LMAX Disruptor / QuickFIX/J / Apache SSHD / ArchUnit | 4.0.0 / 2.3.2 / 2.20.1 / 1.5.1 | Apache-2.0 | \$0 | OSS |
| React / React DOM / Vite / Vitest / TypeScript | 19.0.0 / 6.1.0 / 5.1.2 / 5.7.3 | MIT / Apache-2.0 | \$0 | OSS |
| Testcontainers | 1.21.4 | MIT | \$0 | OSS (requires Docker runtime) |

### 3.2 Proposed Stage 2–8 Additions & External Dependencies
| Item | Purpose | Licence | Cost | Status |
|---|---|---|---|---|
| `Inter` / `IBM Plex Sans` | High-density tabular UI sans font | SIL OFL-1.1 | \$0 | Free for commercial/desktop bundling |
| `JetBrains Mono` / `IBM Plex Mono` | Slashed-zero terminal monospace font | SIL OFL-1.1 | \$0 | Free for commercial/desktop bundling |
| `Lit` (Web Components) | Multi-framework tokenized primitives | BSD-3-Clause | \$0 | OSS |
| `Style Dictionary` | W3C Design Token compiler | Apache-2.0 | \$0 | OSS |
| `Zustand` / `TanStack Query` / `RxJS` | Workspace state, snapshot cache, tick streams | MIT / Apache-2.0 | \$0 | OSS |
| `Electron` | Desktop shell & multi-window manager | MIT | \$0 | OSS |
| `@originjs/vite-plugin-federation` | Micro-frontend module federation | MIT | \$0 | OSS |
| **Live Market Data Feeds & 2027 Holiday Feeds (NSE `IN_EQUITY`, etc.)** | Production ticks & exchange calendars | Commercial / Exchange | **USER-SUPPLIED** | `UNVERIFIED` — simulator used until licensed |
| **Copilot LLM Backend (Stage 8)** | Self-hosted (vLLM/Ollama) vs. External API | OSS vs. Usage-based | **TBD (Gate)** | User decision required before Stage 8 |
