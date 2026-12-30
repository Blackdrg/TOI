# TOI — Final Completion & Production Qualification Report

**Branch:** `fix/backend-integrity`  
**Baseline:** `release/baseline` (`v0.0.0-baseline` at `f93cf8b`)  
**Date:** 2026-12-30

## 1. Executive Summary
The TOI platform has been stabilized, secured, and verified across its core backend and frontend suites:
- **Backend:** **102/102 tests passing** (`.\gradlew.bat test` — `BUILD SUCCESSFUL`).
- **Frontend:** **9/9 test files (36/36 tests) passing** (`vitest run`) and production build passing (`npm run build`, `293.28 kB` main bundle + lazy-loaded `QuantAnalyticsDashboard`).

## 2. Backend Remediation (Phase 1)
- **Kafka Outbox (`KafkaEventPublisher.java`):** Awaits broker acknowledgement (`kafkaTemplate.send(...).get(10, TimeUnit.SECONDS)`) and fails closed when disabled/unconfigured.
- **SFTP Connector (`SftpConnectorService.java`):** Removed `AcceptAllServerKeyVerifier` fallback; fails closed if `FINOPS_SFTP_HOST_KEY_SHA256` is not configured.
- **Low-Latency Execution (`LowLatencyOrderPipeline.java`, `KillSwitchService.java`):** Added tenant-aware kill-switch enforcement (`isOrderSubmissionAllowed(tenantId)`).
- **Scheduler Identity (`OutboxService.java`, `ReconciliationEscalationScheduler.java`, `SurveillanceScheduler.java`, `TenantAccessService.java`):** Replaced `admin1` with provisioned service identity `svc_scheduler`.
- **Security Config (`SecurityConfig.java`):** Removed conflicting `GET /api/v1/webhooks` matcher; `EndpointSecuritySweepTest` passes.
- **WebSocket Concurrency (`MarketStreamWebSocketTest.java`):** Replaced `ArrayList` with `CopyOnWriteArrayList`, eliminating `ConcurrentModificationException` under full-suite execution.
- **API Contracts (`RequestCorrelationFilter.java`, `ApiResponse.java`, `ApiExceptionHandler.java`):** Added `X-Request-Id` correlation filter, standardized `ApiResponse<T>` envelope, and `success: false` + `requestId` in error responses.

## 3. Infrastructure & Build (Phase 2)
- Added Gradle `9.4.1` wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties`).
- Fixed `start.bat` to use `gradlew.bat bootRun --no-daemon`.

## 4. Frontend Redesign & Integration (Phase 3 & 4)
- Updated `tokens.css` and `shell.css` to the institutional graphite design palette.
- Decoupled all 14 active modules (`PORT`, `AUDIT`, `RECONCILIATION`, `SURVEILLANCE`, `ORDER`, `BOOK`, `QUANT`, `OVERVIEW`, `LEDGER`, `DATAQUALITY`, `EXECUTION`, `RISK_OPS`, `APPROVALS`, `NOTEBOOK`) from `<LegacyApp />` in `MfeContent.tsx`.
- Lazy-loaded `QuantAnalyticsDashboard` (`plotly.js`) via `React.lazy` + `Suspense`.

## 5. External Dependencies & Remaining Blockers (`BLOCKED_EXTERNAL`)
The following require external infrastructure or credentials not running in this local workspace:
- Live PostgreSQL, Kafka, Redis, ClickHouse, SFTP, and FIX venue instances (clean-DB Flyway Postgres rehearsal, backup/restore rehearsal, and live venue qualification).
- Playwright browser E2E suite & load-test profiling against live infrastructure.
