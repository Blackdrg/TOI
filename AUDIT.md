# Independent Senior Engineering Audit (`AUDIT.md`)

**Baseline Commit**: `Baseline: initial project state before Stage 1 audit`  
**Baseline Checks**:
- `gradle check --no-daemon`: `BUILD SUCCESSFUL` (51 tests on H2 PostgreSQL-compatibility mode).
- `gradle postgresTest --no-daemon`: **NOT RUN / BLOCKED** — Docker Desktop daemon is off (`docker info` exited `1`).
- `frontend`: `npm test` (`3/3` Vitest), `npm run build` (`tsc -b && vite build` passed), `npm audit` (**3 vulnerabilities: 1 moderate, 2 critical**).
- `python research/independent_recalculation.py`: Exited `0` (14 formula families, self-checked only, not compared against live Java outputs).

---

## 1. Critical & High Severity Bugs, Security & Concurrency Faults

| ID | Severity | Area | Finding | Evidence |
|---|---|---|---|---|
| AUD-01 | **Critical** | Security / Tenant Isolation | `TenantAccessService.assertCanAccessTenant` exists but is **never called** by any controller or service. Users in `TENANT-2` can access/mutate `TENANT-1` accounts. | `TenantAccessService.java`, `TradeController.java`, `RiskController.java` |
| AUD-02 | **Critical** | Ledger / FIFO P&L | `CostBasisAndPnlService.calculateFifo` skips `CANCELLED` and `reversalOfTradeId != null`, **but does NOT skip `AMENDED` original trades**, causing double-counting after `amendTrade`. | `CostBasisAndPnlService.java:20`, `TradeIngestionService.java:178` |
| AUD-03 | **Critical** | Security / MFA | `UserManagementService.verifyMfa` exists but MFA is never enforced on sensitive actions (kill switch, approvals, user creation) when `mfaEnabled=true`. | `UserManagementService.java`, `SecurityConfig.java` |
| AUD-04 | **High** | Data Quality | `DataCleaningService.ingestPriceFile` hashes `new String(rawBytes, UTF_8)` instead of `rawBytes` directly, corrupting SHA-256 on non-UTF-8 bytes. | `DataCleaningService.java:83` |
| AUD-05 | **High** | Execution / Simulator | `LocalExchangeSimulator.simulateFill` hardcodes `Side.BUY` and `LeavesQty(0.0)` regardless of actual order `side` and remaining `leavesQty`. | `LocalExchangeSimulator.java:42-45` |
| AUD-06 | **High** | Workflow / Approvals | `MakerCheckerService.decide` updates `ApprovalRequest` status to `APPROVED` but never dispatches/executes approved actions or exposes pending queue listing. | `MakerCheckerService.java`, `ApprovalController.java` |
| AUD-07 | **High** | Risk / Limits | `RiskLimit.maxVar99` is persisted in `risk_limits` (`V4`) but never checked against simulated VaR in `ExposureService` or `RiskManagementService`. | `RiskLimit.java`, `ExposureService.java` |
| AUD-08 | **High** | Ledger / API | `TradeController` has no endpoints for `cancelTrade`, `amendTrade`, `idempotencyKey`, FIFO P&L, FX conversion, or dividend entitlements. | `TradeController.java` |
| AUD-09 | **High** | Frontend / Vulnerabilities | `npm audit` reports 3 vulnerabilities (1 moderate, 2 critical) in frontend dependencies; UI lacks functional screens/controls for most modules. | `frontend/package.json`, `frontend/src/App.tsx` |

---

## 2. Unwired / Dead Code & Incomplete Wiring

| ID | Area | Finding | Evidence |
|---|---|---|---|
| AUD-10 | Ledger / Dead Entities | `com.finops.platform.ledger.Order`, `Execution`, and `com.finops.platform.referencedata.PriceTick` are JPA entities with tables in `V1`, but have no repositories, services, or callers. | `Order.java`, `Execution.java`, `PriceTick.java` |
| AUD-11 | Connectors / SFTP | `SftpConnectorService` is never wired into `DataCleaningService` or any controller/scheduler. | `SftpConnectorService.java` |
| AUD-12 | Connectors / FIX | `FixOrderGateway` (`quickfix.Application`) is not wired to `OrderExecutionService` or `LocalExchangeSimulator`. | `FixOrderGateway.java` |
| AUD-13 | Audit / Pagination | `AuditController.listAuditEvents()` returns unbounded `findAllByOrderBySeqNoAsc()` without pagination. | `AuditController.java` |

---

## 3. Mismatches (Config, `.env.example`, Docs, Python, Migrations)

| ID | Category | Mismatch | Evidence |
|---|---|---|---|
| AUD-14 | `.env.example` vs `application.yml` | `.env.example` defines `FINOPS_KAFKA_BOOTSTRAP_SERVERS` and `FINOPS_CLICKHOUSE_URL`, but `application.yml` does not bind them to `spring.kafka.bootstrap-servers` or `finops.connectors.timeseries.url`. | `.env.example`, `application.yml` |
| AUD-15 | `.env.example` vs Code | `SftpConnectorService` reads `FINOPS_SFTP_PORT` and `FINOPS_SFTP_PASSWORD`, which are missing from `.env.example` and `CREDENTIALS_REQUIRED.md`. | `SftpConnectorService.java`, `.env.example`, `CREDENTIALS_REQUIRED.md` |
| AUD-16 | Docs vs Behavior | `README.md` instructs `docker compose up -d` without noting `FINOPS_DB_PASSWORD` is mandatory in `docker-compose.yml`, and does not document `V7`–`V11` or `gradle postgresTest`. | `README.md`, `docker-compose.yml` |
| AUD-17 | Python vs Java | `research/independent_recalculation.py` checks hardcoded standalone examples instead of reading and verifying actual Java-computed outputs. | `research/independent_recalculation.py` |
| AUD-18 | Frontend vs Backend | `frontend/src/App.tsx` lacks Trade booking/cancel/amend/FIFO P&L, Data Quality ingest/resolve, Recon exception approve/reject, Risk Exposure/VaR/Options/Backtest, Surveillance rules/cases/metrics, Execution cancel/replace, and Approvals list/decide. | `frontend/src/App.tsx`, `frontend/src/api/client.ts` |
