# Financial Operations Platform — Gap Register (Step 1 Audit)

**Audit Date**: 2026-12-16  
**Repository**: `c:\Users\mehta\Desktop\TOI`  
**Audit Rule**: Codebase inspected directly; no code modified in Step 1. Earlier completion claims treated as unproven until verified against actual files and tests.

Status Legend:
- **complete**: Implemented, wired end-to-end, and backed by passing tests.
- **partial**: Partially implemented or missing key edge cases/persistence/config/tests.
- **missing**: Not implemented.
- **unwired**: Code exists in isolation but is not connected to the production flow or scheduler.

---

## Stage A: Foundation

| ID | Requirement | Status | File Evidence | Severity | Planned Test |
|---|---|---|---|---|---|
| A1 | PostgreSQL verified via Testcontainers (real Postgres, not H2 only) | **partial (blocked: Docker off)** | `PostgresContainerIT.java`, `build.gradle.kts` (`postgresTest` task) — Docker Desktop daemon not running on host | Critical | `gradle postgresTest` using `PostgreSQLContainer("postgres:17-alpine")` |
| A2 | Trade amend & cancel with compensating ledger entries and maker-checker linkage | **complete** | `TradeIngestionService.java` (`cancelTrade`, `amendTrade`), `Trade.java` (`amendedFromTradeId`, `status`) | High | `StageAFoundationHardeningTest.supportsIdempotencyCancelAmendFifoPnlFxAndDividends` (PASSED) |
| A3 | Cost basis (FIFO), realised & unrealised P&L, FX conversion, cash & dividend entitlements | **complete** | `CostBasisAndPnlService.java`, `FxConversionService.java`, `DividendEntitlementService.java` | High | `StageAFoundationHardeningTest.supportsIdempotencyCancelAmendFifoPnlFxAndDividends` (PASSED) |
| A4 | Multi-year holiday calendars & settlement cycles (IN, US, EU, UK), GBP, cited sources & effective dates | **complete** | `application.yml` (`US_EQUITY`, `IN_EQUITY`, `UK_EQUITY`, `EU_EQUITY`, `GBP`, 2026-2027, cited sources; non-fixed 2027+ marked UNVERIFIED) | Medium | `StageAFoundationHardeningTest` + `SettlementDateCalculatorTest` (PASSED) |
| A5 | Idempotency keys on trades & `@Version` optimistic locking on mutable entities | **complete** | `V7__stage_a_foundation_hardening.sql`, `Trade.java`, `ApprovalRequest.java`, `DataConflict.java`, `ReconciliationException.java`, `SurveillanceRuleVersion.java`, `SurveillanceCase.java`, `ExecutionOrder.java` | High | `StageAFoundationHardeningTest` (PASSED) |
| A6 | Tamper-evident audit chain safe under concurrent writes | **complete** | `AuditChainHead.java`, `AuditChainHeadRepository.java` (`PESSIMISTIC_WRITE`), `AuditLogService.java` | Critical | `StageAFoundationHardeningTest.auditChainRemainsValidUnderConcurrentWrites` (PASSED, 12 threads) |
| A7 | Security: MFA, DB-backed user management, tenant isolation, encryption, no default passwords | **complete** | `PlatformUser.java`, `DbUserDetailsService.java`, `UserManagementService.java`, `TotpMfaService.java`, `AesGcmEncryptionService.java`, `TenantAccessService.java`, `SecurityConfig.java` | Critical | `StageAFoundationHardeningTest.enforcesEncryptionMfaAndTenantIsolation` (PASSED) |

---

## Stage B: Data Quality

| ID | Requirement | Status | File Evidence | Severity | Planned Test |
|---|---|---|---|---|---|
| B1 | Stale, duplicate, completeness & range checks with configurable market-aware staleness and safe parse error handling | **complete** | `DataCleaningService.java` (`finops.dataquality.max-staleness-hours`), safe parsing in `CsvPriceParser.java`, `FixedWidthPriceParser.java`, `FixPriceParser.java`, `Iso20022PriceParser.java` | Medium | `StageBDataQualityHardeningTest.detectsStaleDuplicateIncompleteOutOfRangeAndAppliesSymbolChange` (PASSED) |
| B2 | Zero-MAD handling (avoid `Double.POSITIVE_INFINITY` breaking JSON/DB) | **complete** | `MadOutlierDetector.java` (Iglewicz-Hoaglin MeanAD fallback & finite ±100.0 bound) | Medium | `StageBDataQualityHardeningTest.handlesZeroMadWithoutInfinityOrNaN` (PASSED) |
| B3 | Symbol changes updating effective-dated identifier mappings | **complete** | `InstrumentIdentifier.java` (`closeEffectiveTo`), `DataCleaningService.applySymbolChange`, `DataQualityController.java` (`/identifiers/symbol-change`) | Medium | `StageBDataQualityHardeningTest.detectsStaleDuplicateIncompleteOutOfRangeAndAppliesSymbolChange` (PASSED) |
| B4 | ISO 20022 parser (`semt`/`setr`/`camt` XML) | **complete** | `FileFormat.java` (`ISO20022`), `Iso20022PriceParser.java` (XXE-protected) | Medium | `StageBDataQualityHardeningTest.parsesIso20022AndHandlesMalformedRecordsWithoutCrashing` (PASSED) |
| B5 | Malformed-file tests across all formats | **complete** | `StageBDataQualityHardeningTest.java`, `FailureResilienceTest.java` | Medium | `StageBDataQualityHardeningTest` (PASSED) |

---

## Stage C: Reconciliation

| ID | Requirement | Status | File Evidence | Severity | Planned Test |
|---|---|---|---|---|---|
| C1 | Many-to-one matching (N internal trades to 1 external confirmation) | **complete** | `ReconciliationEngineService.java` (Layer 3b `MANY_TO_ONE`) | High | `StageCReconciliationHardeningTest.matchesManyToOneReconcilesCashAndPositionsPersistsModelAndEscalates` (PASSED) |
| C2 | Cash & position reconciliation | **complete** | `CashAndPositionReconciliationService.java`, `ReconciliationController.java` (`/positions/reconcile`, `/cash/reconcile`) | High | `StageCReconciliationHardeningTest.matchesManyToOneReconcilesCashAndPositionsPersistsModelAndEscalates` (PASSED) |
| C3 | Labelled dataset format, fail-risk model training, versioning & DB persistence | **complete** | `V8__stage_c_reconciliation_hardening.sql`, `FailRiskModelVersion.java`, `FailRiskModelService.java`, `ReconciliationController.java` (`/fail-model/train`) | High | `StageCReconciliationHardeningTest.matchesManyToOneReconcilesCashAndPositionsPersistsModelAndEscalates` (PASSED) |
| C4 | Escalation scheduler wired to run automatically | **complete** | `FinOpsPlatformApplication.java` (`@EnableScheduling`), `ReconciliationEscalationScheduler.java` | Medium | `StageCReconciliationHardeningTest.matchesManyToOneReconcilesCashAndPositionsPersistsModelAndEscalates` (PASSED) |
| C5 | Market penalty rules with cited sources, effective dates & externalized config | **complete** | `PenaltyConfigProperties.java`, `FailPenaltyCalculator.java`, `application.yml` (UNVERIFIED rates explicitly marked) | Medium | `FailRiskPredictorAndPenaltyTest` + `application.yml` config |

---

## Stage D: Risk

| ID | Requirement | Status | File Evidence | Severity | Planned Test |
|---|---|---|---|---|---|
| D1 | Correlated multi-asset Monte Carlo (Cholesky decomposition) | **complete** | `VarEngine.java` (`correlatedMonteCarlo`, `cholesky`) | High | `StageDRiskHardeningTest.computesCorrelatedCholeskyMonteCarloComponentVarAndLiquidityAdjustedVar` (PASSED) |
| D2 | GARCH(1,1) volatility model | **complete** | `VolatilityAndCorrelationModel.java` (`garch11Volatility`) | Medium | `StageDRiskHardeningTest.computesGarch11AndDataDrivenLedoitWolfShrinkage` (PASSED) |
| D3 | Data-driven shrinkage intensity (Ledoit-Wolf) | **complete** | `VolatilityAndCorrelationModel.java` (`estimateShrinkageAlpha`, `autoShrinkageCorrelation`) | Medium | `StageDRiskHardeningTest.computesGarch11AndDataDrivenLedoitWolfShrinkage` (PASSED) |
| D4 | Component VaR & Liquidity-Adjusted VaR (LVaR) | **complete** | `VarEngine.java` (`componentVar`, `liquidityAdjustedVar`) | Medium | `StageDRiskHardeningTest.computesCorrelatedCholeskyMonteCarloComponentVarAndLiquidityAdjustedVar` (PASSED) |
| D5 | Implied volatility solver (Newton-Raphson / bisection) | **complete** | `OptionPricingModel.java` (`impliedVolatility`), `RiskController.java` (`/options/implied-vol`) | Medium | `StageDRiskHardeningTest.solvesImpliedVolatilityAndHandlesOptionAndBacktestEdgeCases` (PASSED) |
| D6 | Edge cases for option pricing (T=0, r=0) & backtests (0/clustered breaches) | **complete** | `OptionPricingModel.java`, `VarBacktester.java` | Medium | `StageDRiskHardeningTest.solvesImpliedVolatilityAndHandlesOptionAndBacktestEdgeCases` (PASSED) |

---

## Stage E: Surveillance

| ID | Requirement | Status | File Evidence | Severity | Planned Test |
|---|---|---|---|---|---|
| E1 | Persistent ingestion of new/modify/cancel/fill order lifecycle events | **complete** | `V9__stage_e_surveillance_hardening.sql`, `SurveillanceOrderEvent.java`, `SurveillanceService.ingestOrderEvent`, `SurveillanceController.java` (`/events`) | High | `StageESurveillanceHardeningTest.ingestsLifecycleEventsScansOnScheduleAndReplaysBookState` (PASSED) |
| E2 | Scheduled surveillance detection | **complete** | `SurveillanceScheduler.java` (`@Scheduled`), `SurveillanceService.scanPendingOrderEvents` | Medium | `StageESurveillanceHardeningTest.ingestsLifecycleEventsScansOnScheduleAndReplaysBookState` (PASSED) |
| E3 | Positive AND negative scenarios for every rule | **complete** | `StageESurveillanceHardeningTest.evaluatesPositiveAndNegativeScenariosForEveryRuleWithPrecisionAndRecall` | Medium | `StageESurveillanceHardeningTest` (PASSED, 12 scenarios across all 6 rules) |
| E4 | Order-book state replay & precision/recall from labelled benchmark cases | **complete** | `OrderBookReplayBuilder.java`, `SurveillanceService.evaluateLabeledBenchmark` | Medium | `StageESurveillanceHardeningTest` (`precision=1.0`, `recall=1.0`, PASSED) |

---

## Stage F: Execution

| ID | Requirement | Status | File Evidence | Severity | Planned Test |
|---|---|---|---|---|---|
| F1 | Persisted kill switch & safe-mode state (survives restart) | **complete** | `V10__stage_f_execution_hardening.sql`, `ExecutionSafetyState.java`, `KillSwitchService.java` | Critical | `StageFExecutionHardeningTest.persistsKillSwitchPostsFillsToLedgerSupportsCancelReplaceAndSimulatesFixGapRecovery` (PASSED) |
| F2 | Partial & full fills automatically posted to the ledger (`TradeIngestionService`) | **complete** | `OrderExecutionService.java` (`recordFill` posts to `TradeIngestionService` with idempotency key) | Critical | `StageFExecutionHardeningTest` (PASSED) |
| F3 | Cancel & Replace order lifecycle | **complete** | `ExecutionOrder.java` (`replace`), `OrderExecutionService.java` (`cancelOrder`, `replaceOrder`), `ExecutionController.java` | High | `StageFExecutionHardeningTest` (PASSED) |
| F4 | FIX session recovery (`ResendRequest` gap recovery) & local exchange simulator | **complete** | `LocalExchangeSimulator.java` (`simulateFill`, `processInboundSequence`, `recoverResend`) | High | `StageFExecutionHardeningTest` (PASSED) |
| F5 | Proof that LMAX Disruptor path cannot bypass pre-trade checks or overflow silently | **complete** | `LowLatencyOrderPipeline.java` (`tryPublishChecked` + non-blocking `tryNext()`), `LoadAndLatencyBenchmarkTest` | Critical | `StageFExecutionHardeningTest` + `LoadAndLatencyBenchmarkTest` (PASSED) |

---

## Stage G: Connectors

| ID | Requirement | Status | File Evidence | Severity | Planned Test |
|---|---|---|---|---|---|
| G1 | SFTP connector (with local SFTP simulator test) | **complete** | `SftpConnectorService.java` (Apache MINA SSHD, fails fast when unconfigured) | High | `StageGConnectorsHardeningTest.sftpConnectorFailsWhenUnconfiguredAndDownloadsFromLocalSftpServer` (PASSED) |
| G2 | Transactional outbox pattern for reliable event publishing | **complete** | `V11__stage_g_connectors_outbox.sql`, `OutboxEvent.java`, `OutboxService.java`, wired into `TradeIngestionService.java` | High | `StageGConnectorsHardeningTest.outboxPublishesRetriesAndDeadLettersAndClickHouseReceivesTicks` (PASSED) |
| G3 | Kafka consumers, ClickHouse ingestion wiring, retries & dead-letter handling | **complete** | `KafkaEventConsumer.java` (`.dlq`), `ClickHouseTickStore.java` (wired into `DataCleaningService.java`), `OutboxService.java` (exponential-backoff retries & `DEAD_LETTER`) | High | `StageGConnectorsHardeningTest` (local SFTP + local ClickHouse HTTP server + DLQ, PASSED) |

---

## Stage H: Frontend & Reporting

| ID | Requirement | Status | File Evidence | Severity | Planned Test |
|---|---|---|---|---|---|
| H1 | Screens for every module (Login, Trades/Positions, Data Quality, Recon, Risk, Surveillance, Execution, Approvals) + exports | **complete** | `frontend/src/App.tsx`, `frontend/src/api/client.ts` (`buildCsv` + JSON report export + 8 module tabs) | High | `frontend/src/App.test.tsx` (3 Vitest tests PASSED) & `npm run build` |
| H2 | Validation, error states, and automated UI tests (Vitest / Testing Library) | **complete** | `frontend/package.json`, `frontend/vite.config.ts`, `frontend/src/App.test.tsx` | High | `npm test` (`vitest run`: 3/3 PASSED) |

---

## Stage I: Verification & Credentials

| ID | Requirement | Status | File Evidence | Severity | Planned Test |
|---|---|---|---|---|---|
| I1 | Independent Python recalculation covering ALL formulas | **complete** | `research/independent_recalculation.py` (14 formula families) | Medium | `python research/independent_recalculation.py` (PASSED) |
| I2 | Strict ArchUnit module boundary rules across ALL modules | **complete** | `ModuleArchitectureTest.java` (7 ArchUnit rules across all 11 packages) | Medium | `ModuleArchitectureTest` (7/7 PASSED) |
| I3 | Concurrency tests across audit, ledger, and execution | **complete** | `ConcurrencyStressTest.java`, `StageAFoundationHardeningTest.java` | High | `ConcurrencyStressTest` (8 threads, PASSED) |
| I4 | `CREDENTIALS_REQUIRED.md` & `.env.example` with placeholders only; no hardcoded default passwords/secrets in code | **complete** | `CREDENTIALS_REQUIRED.md`, `.env.example`, `SecurityConfig.java`, `application.yml`, `docker-compose.yml` | Critical | Verified zero hardcoded secrets in `src/main` |
