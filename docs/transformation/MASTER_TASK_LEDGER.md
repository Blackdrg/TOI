# TOI — Master Task Ledger

| ID | Phase | Description | Priority | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **T-001** | Phase 0 | Baseline branch, tag, inventory, `phase0_baseline_matrix.md` | P0 | **VERIFIED** | `release/baseline`, `v0.0.0-baseline` |
| **T-100** | Phase 1 | P0 fixes (Kafka ack, SFTP fail-closed, tenant kill-switch, `svc_scheduler`, WebSocket concurrency, SecurityConfig) | P0 | **VERIFIED** | `.\gradlew.bat test` 100/100 passing (`c8fd654`) |
| **T-101** | Phase 1 | `RequestCorrelationFilter` automated tests + `ApiExceptionHandler` `requestId` | P1 | **VERIFIED** | `RequestCorrelationFilterTest` (2/2 passing) |
| **T-102** | Phase 1 | `ApiResponse` envelope adoption & controller audit | P1 | **NOT_STARTED** | `ApiResponse.java` created |
| **T-103** | Phase 1 | Tenant-scoped reconciliation batching & P1 verification | P1 | **NOT_STARTED** | `Phase3ReconciliationIntegrationTest` passes |
| **T-104** | Phase 1 | Webhook delivery, retry, signature, & receiver test | P1 | **NOT_STARTED** | — |
| **T-105** | Phase 1 | ClickHouse deterministic provisioning & health check | P1 | **NOT_STARTED** | `ClickHouseTickStore` |
| **T-106** | Phase 1 | FIX bridge session lifecycle & recovery verification | P1 | **NOT_STARTED** | `FixExecutionBridgeTest` passes |
| **T-201** | Phase 2 | Gradle `9.4.1` wrapper & `start.bat` fix | P0 | **VERIFIED** | `e8ad5ea`, `7c45ff2` |
| **T-202** | Phase 2 | Clean-DB Flyway migration rehearsal & Docker Compose verification | P1 | **NOT_STARTED** | — |
| **T-203** | Phase 2 | Observability (Actuator health/readiness/liveness, metrics) | P1 | **NOT_STARTED** | — |
| **T-301** | Phase 3/4 | Institutional graphite tokens (`tokens.css`, `shell.css`) & 14 modules decoupled from `<LegacyApp />` | P0 | **VERIFIED** | `npm run build` + `vitest run` (36/36) |
| **T-401** | Phase 5/6/7 | Performance budgets, Playwright E2E, & `FINAL_COMPLETION_REPORT.md` | P1 | **NOT_STARTED** | — |
