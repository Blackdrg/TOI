# Financial Operations Platform

Private, self-hosted modular monolith built on **Java 25 (LTS)**, **Spring Boot 4.1.3**, **PostgreSQL / Flyway (`V1`–`V11`)**, **LMAX Disruptor 4.0.0**, **TypeScript + React 19**, and **Python 3.11** independent model verification.

## Prerequisites & Credentials

Copy `.env.example` to `.env` and set required values (especially `FINOPS_DB_PASSWORD` before running `docker compose up -d`). See `CREDENTIALS_REQUIRED.md` for all environment variables.

## Implemented Modules

Enforced at build/test time via `ModuleArchitectureTest` (7 ArchUnit rules):

- **Foundation** (`common`, `referencedata`, `ledger`, `audit`, `workflow`, `security`): `BigDecimal` precision (`HALF_EVEN`), fail-fast `MissingDataException`, append-only bitemporal ledger with idempotency/cancel/amend, FIFO cost basis & P&L, FX conversion, dividend entitlements, `US`/`IN`/`UK`/`EU` calendars, DB-backed RBAC + TOTP MFA + AES-256-GCM encryption + tenant isolation, and `PESSIMISTIC_WRITE`-locked SHA-256 audit log.
- **Data Cleaning** (`dataquality`): Immutable raw file SHA-256 storage, parsers (`CSV`, `FIXED_WIDTH`, `XML`, `FIX`, `SWIFT`, `ISO20022`), effective-dated identifiers & symbol changes, MAD outlier detection with finite zero-MAD fallback, corporate-action adjustments, and conflict review queue.
- **Reconciliation** (`reconciliation`): `EXACT`, `TOLERANCE`, `ONE_TO_MANY`, `MANY_TO_ONE`, `SCORED` matching, cash & position statement reconciliation, persisted/versioned logistic regression fail-risk model, `@Scheduled` SLA escalation, and configurable market penalty rules.
- **Risk** (`risk`): Exposure, PnL, concentration & `maxVar99` limits, Black–Scholes + Greeks + CRR binomial + implied volatility, EWMA, GARCH(1,1), Ledoit–Wolf shrinkage, Historical/Parametric/Cholesky Monte Carlo VaR & ES, Component & Liquidity-Adjusted VaR, stress testing, and Kupiec/Christoffersen backtesting.
- **Surveillance** (`surveillance`): Persisted order lifecycle ingestion, `@Scheduled` scanning, 6 abuse detectors, versioned/approved rules, order-book replay, labelled benchmark precision/recall, and regulatory reports.
- **Execution** (`execution`): Persisted kill switch & safe mode, pre-trade controls, fill-to-ledger posting, cancel/replace, `TWAP`/`VWAP`/`POV`/`ALMGREN_CHRISS`, square-root market impact, smart order routing, local exchange simulator, and pre-trade-checked LMAX Disruptor ring buffer.
- **Connectors** (`connectors`): Apache MINA SSHD SFTP, transactional outbox with retries & `DEAD_LETTER`, Kafka producer/DLQ consumer, QuickFIX/J gateway, and ClickHouse tick store.

## Running & Verifying

### Backend (Java 25 + Spring Boot 4.1.3)
```bash
gradle check --no-daemon
# With Docker Desktop running for real PostgreSQL 17 Testcontainers:
gradle postgresTest --no-daemon
```

### Frontend (TypeScript + React + Vitest)
```bash
cd frontend
npm install
npm test
npm run build
```

### Independent Python Model Recalculation
```bash
python research/independent_recalculation.py
```
