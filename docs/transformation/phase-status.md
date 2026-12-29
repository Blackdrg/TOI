# TOI — Phase Status Matrix

| Phase | Scope | Status | Evidence |
| :--- | :--- | :--- | :--- |
| **Phase 0** | Engineering Baseline | **VERIFIED** | `release/baseline`, `v0.0.0-baseline`, `phase0_baseline_matrix.md` |
| **Phase 1 (P0)** | Outbox ack, SFTP fail-closed, tenant kill-switch, `svc_scheduler`, WebSocket concurrency, SecurityConfig | **VERIFIED** | `.\gradlew.bat test` 100/100 passing |
| **Phase 1 (P1 & Contracts)** | `RequestCorrelationFilter`, `ApiResponse` envelope | **IMPLEMENTED** | `ApiResponse.java`, `RequestCorrelationFilter.java`, `compileJava` |
| **Phase 2** | Gradle `9.4.1` wrapper, `start.bat` `bootRun` | **PARTIALLY VERIFIED** | `gradlew.bat` verified; Docker/ClickHouse/Kafka/Redis live provisioning **BLOCKED** (no external infra running) |
| **Phase 3 & 4** | Institutional graphite tokens, `shell.css`, all active modules decoupled from `<LegacyApp />` | **VERIFIED** | `npm run build` + `vitest run` (36/36 passing) |
| **Phase 5, 6, 7** | Lazy-loaded `QUANT`, performance/E2E qualification | **PARTIALLY VERIFIED** | Bundle split verified; Playwright E2E & load tests pending |
