# Human Action Required — Commercial Launch Blockers

This document lists **strictly non-code** items that require human, legal, compliance, or vendor action before commercial production launch.

## 1. Production Credentials & Secrets (Inject via Vault / AWS KMS / External Secrets)
- `FINOPS_DB_URL`, `FINOPS_DB_USER`, `FINOPS_DB_PASSWORD`: Managed PostgreSQL 17 production cluster credentials.
- `FINOPS_ENCRYPTION_KEY` / `FINOPS_KMS_KEY_ARN` / `VAULT_ADDR`: Production 256-bit AES-GCM key or KMS/HSM key ARN.
- `FINOPS_MARKETDATA_API_KEY`: Licensed market data provider key (e.g., Polygon/Refinitiv/Bloomberg).
- `FINOPS_AI_API_KEY`: Production LLM provider key for AI Copilot.
- `FINOPS_BROKER_API_KEY`: Live FIX/Broker gateway credentials.
- `FINOPS_SFTP_HOST`, `FINOPS_SFTP_USER`, `FINOPS_SFTP_PRIVATE_KEY_PATH`, and pinned `known_hosts` fingerprint.
- `FINOPS_KAFKA_BOOTSTRAP_SERVERS`, `FINOPS_CLICKHOUSE_URL`, `FINOPS_CLICKHOUSE_USER`, `FINOPS_CLICKHOUSE_PASSWORD`.

## 2. Market Data, Holiday Calendars & Penalty Rates
- **2027 `IN_EQUITY` Holidays**: Obtain official NSE India 2027 holiday circular and add `2027` to `finops.reference.holidays.IN_EQUITY.verified-years` (enforced by `ProdReferenceDataValidator`).
- **Unverified Penalty & Financing Rates**: Replace `UNVERIFIED` sources in `application.yml` for `US_EQUITY` (DTCC/TMPG), `IN_EQUITY` (SEBI/NCL), and `UK_EQUITY` (CREST) with signed-off custodian/exchange schedules.
- **UK & EU T+1 (`2027-10-11`)**: Legal/operations sign-off on FCA/AST and ESMA CSDR T+1 cutover rules and exemptions.

## 3. Legal, Compliance & Security Sign-Offs
- **External Penetration Test**: Commission an independent pen test against staging before onboarding client funds/data.
- **Surveillance Calibration**: Compliance sign-off on `WASH_TRADE`, `LAYERING`, `SPOOFING`, `MARKING_THE_CLOSE`, `UNUSUAL_VOLUME`, and `FRONT_RUNNING` thresholds and regulatory report formats.
- **Commercial Terms & Billing**: Finalize client SLA, pricing tiers, and WORM S3 bucket retention policies with legal/compliance.
