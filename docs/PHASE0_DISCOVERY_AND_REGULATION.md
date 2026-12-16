# Phase 0: Discovery & Regulation Sign-Off Template

## 1. Initial Scope Selection
- **First Customer Type**: `[ ] Broker  [ ] Asset Manager  [ ] Prop Firm`
- **Primary Market / Jurisdiction**: `[ ] US (SEC/FINRA)  [ ] India (SEBI/NSE/BSE)  [ ] EU (MiFID II/MAR/DORA)`
- **Initial Asset Class**: `Cash Equities` (recommended starting point)
- **Named Design Partner**: `____________________`

## 2. Operations, Risk & Compliance Interviews (Minimum 10 Staff)
| # | Role | Daily Volumes | File Formats | Manual Steps | Cost of Errors |
|---|---|---|---|---|---|
| 1 | | | | | |
| 2 | | | | | |
| ... | | | | | |
| 10 | | | | | |

## 3. Regulatory Mapping & Market Data Licences
- **Regulatory Adviser**: `____________________`
- **Applicable Rules**:
  - [ ] Order/trade retention & audit trail rules
  - [ ] Algorithmic order routing exchange/regulator approval (Phase 6)
  - [ ] Market abuse reporting (MAR STOR / FINRA 4530 / SEBI)
- **Market Data Licences**:
  - [ ] Storage & historical retention rights verified
  - [ ] Derived data & redistribution restrictions documented

## 4. Measurable Acceptance Targets
- **Reconciliation Match Rate**: `>= 99.5%` (exact + tolerance + 1-to-N)
- **Surveillance False-Alarm Rate / Precision**: `Precision >= __%`, `Recall >= __%`
- **Order Pipeline Latency (p99)**: `< __ ms`
- **Availability / Uptime**: `99.95%`
- **RPO / RTO**: `RPO = 0 (ledger)`, `RTO <= 15 min`
- **Calculation Tolerance**: `BigDecimal` exact for money/qty; `<= 1e-6` for statistical models

**Exit Gate Sign-Off**:
- Design Partner Signature: `____________________` Date: `__________`
- Compliance / Regulatory Adviser: `____________________` Date: `__________`
