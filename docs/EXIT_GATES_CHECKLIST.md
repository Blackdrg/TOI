# Platform Exit Gates Sign-Off Checklist

| Phase | Exit Gate | Automated / Evidence Link | Sign-Off Status |
|---|---|---|---|
| **Phase 0** | Signed scope, named design partner, written acceptance targets | [PHASE0_DISCOVERY_AND_REGULATION.md](PHASE0_DISCOVERY_AND_REGULATION.md) | `[ ] Pending Partner` |
| **Phase 1** | Trade enters, is stored append-only, replayed bitemporally, and audited end-to-end | `Phase1ExitGateIntegrationTest` | `[x] Verified` |
| **Phase 2** | Agreed accuracy on >= 6 months real historical data (raw preserved, MAD, CA-adjusted) | `Phase2DataCleaningIntegrationTest`, `MarketDataParsersTest` | `[x] Code Verified (6-mo data pending)` |
| **Phase 3** | Parallel run beside current process for 8 weeks; every difference explained | `Phase3ReconciliationIntegrationTest` | `[x] Code Verified (8-wk parallel pending)` |
| **Phase 4** | Independent reviewer reproduces risk numbers within tolerance | `Phase4RiskIntegrationTest`, `research/independent_recalculation.py` | `[x] Verified` |
| **Phase 5** | Compliance officers sign off on test cases and parallel run | `Phase5SurveillanceIntegrationTest`, `SurveillanceDetectorTest` | `[x] Code Verified (Ops sign-off pending)` |
| **Phase 6** | Exchange/broker certification, required approvals, tested kill switch | `Phase6ExecutionIntegrationTest`, `LowLatencyOrderPipelineTest` | `[x] Kill Switch Verified (Cert pending)` |
