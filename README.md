# Financial Operations Platform

Private, self-hosted modular monolith built on **Java 25 (LTS)**, **Spring Boot 3.5.0**, **PostgreSQL / Flyway**, **LMAX Disruptor**, **TypeScript + React**, and **Python** model verification.

## Implemented Phases & Modules

Enforced at build/test time via `ModuleArchitectureTest` (ArchUnit):

- **Phase 1 — Foundation** (`common`, `referencedata`, `ledger`, `audit`, `workflow`, `security`):
  - Explicit `BigDecimal` precision & `HALF_EVEN` rounding (`DecimalRules`), fail-fast on missing data (`MissingDataException`).
  - Append-only ledger (`Trade`, `CashMovement`) with bitemporal `(eventTime, recordedTime)` replay (`LedgerReplayService`).
  - Config-driven currencies, holiday calendars, time zones, and settlement cycles (`SettlementDateCalculator`).
  - RBAC (`SecurityConfig`), four-eyes maker-checker (`MakerCheckerService`), and SHA-256 hash-chained tamper-evident audit log (`AuditLogService`).
- **Phase 2 — Data Cleaning** (`dataquality`):
  - Immutable raw file storage with SHA-256 hashing (`RawIngestFile`).
  - Parsers for `CSV`, `FIXED_WIDTH`, `XML` (XXE-protected), `FIX`, and `SWIFT`.
  - Effective-dated identifier mapping (`InstrumentIdentifier`), MAD outlier detection (`z = 0.6745 * (x - median) / MAD`), corporate-action-adjusted vs. unadjusted prices, and source-ranked conflict review queue (`DataConflict`).
- **Phase 3 — Reconciliation & Failed Trades** (`reconciliation`):
  - Layered matching (`EXACT` → `TOLERANCE` → `ONE_TO_MANY` → `SCORED`), break classification, trainable logistic regression fail-risk predictor (`FailRiskPredictor`), market-specific penalties (`FailPenaltyCalculator`), and human-approved exception queue.
- **Phase 4 — Risk Management** (`risk`):
  - Exposure, PnL, concentration & limit breaches (`ExposureService`), Black–Scholes & CRR binomial option pricing with Greeks (`OptionPricingModel`), EWMA volatility & shrinkage correlation, Historical/Parametric/seeded Monte Carlo VaR & Expected Shortfall (`VarEngine`), stress testing (`StressTestEngine`), and Kupiec/Christoffersen backtesting (`VarBacktester`).
- **Phase 5 — Compliance & Surveillance** (`surveillance`):
  - Versioned/approved rules, per-trader/account/security statistical baselines, 6 market abuse detectors (`WASH_TRADE`, `SPOOFING`, `LAYERING`, `FRONT_RUNNING`, `MARKING_THE_CLOSE`, `UNUSUAL_VOLUME`), case management with order-book replay, precision/recall metrics, and regulatory reporting.
- **Phase 6 — Trade Execution & Low-Latency Path** (`execution`):
  - Strict order state machine (`OrderState`), pre-trade controls (`PreTradeControlService`), global kill switch & safe mode (`KillSwitchService`), `TWAP`/`VWAP`/`POV`/`ALMGREN_CHRISS` scheduling, square-root market impact model (`MarketImpactModel`), smart order routing (`SmartOrderRouter`), implementation shortfall tracking, and LMAX Disruptor ring-buffer pipeline (`LowLatencyOrderPipeline`).

## Running & Verifying

### Backend (Java 25 + Spring Boot)
```bash
docker compose up -d
gradle check --no-daemon
```

### Frontend (TypeScript + React)
```bash
cd frontend
npm install
npm run build
npm run dev
```

### Independent Python Model Recalculation
```bash
python research/independent_recalculation.py
```

### Container & Private Cloud Deployment
- Docker: `Dockerfile`
- Kubernetes: `deploy/k8s/deployment.yaml`
- Terraform: `deploy/terraform/main.tf`
