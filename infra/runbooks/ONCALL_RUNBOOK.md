# TOI Institutional Platform — On-Call Runbook

## 1. CircuitBreakerGuard OPEN (External Vendor Outage)
- **Alert:** `FinOpsCircuitBreakerOpen`
- **Action:** Check `/actuator/health` and vendor status page. Verify fallback/sandbox mode is not inadvertently active in prod.

## 2. Reconciliation Break Spike (`WP-06`)
- **Alert:** `FinOpsReconBreakRateHigh`
- **Action:** Inspect latest `BATCH-*` in `ReconciliationWorkbench`, verify Custodian/Clearing SFTP/CSV ingestion logs, and escalate to Ops Checker.

## 3. PostgreSQL / Kafka Lag
- **Alert:** `FinOpsKafkaConsumerLagHigh`
- **Action:** Scale `finops-backend` HPA replicas and verify HikariCP connection pool saturation.
