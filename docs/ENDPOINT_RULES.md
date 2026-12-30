# Endpoint Authorization & Security Rules (`ENDPOINT_RULES.md`)

| Method | Path | Allowed Roles | Tenant Scoped | MFA Required |
|---|---|---|---|---|
| `GET` | `/actuator/health` | `PERMIT_ALL` | No | No |
| `GET` | `/api/v1/auth/me` | `AUTHENTICATED` | No | No |
| `POST` | `/api/v1/auth/change-password` | `AUTHENTICATED` | No | No |
| `POST` | `/api/v1/auth/mfa/confirm` | `AUTHENTICATED` | No | No |
| `GET` | `/api/v1/audit` | `ADMIN`, `COMPLIANCE_OFFICER`, `OPS_CHECKER` | No | No |
| `GET` | `/api/v1/audit/verify` | `ADMIN`, `COMPLIANCE_OFFICER`, `OPS_CHECKER` | No | No |
| `POST` | `/api/v1/users` | `ADMIN` | No | Yes |
| `POST` | `/api/v1/users/{username}/mfa/unlock` | `ADMIN` | No | Yes (different approver) |
| `POST` | `/api/v1/users/{username}/mfa/enroll` | `ADMIN`, `SELF` | No | No |
| `POST` | `/api/v1/users/{username}/mfa/verify` | `ADMIN`, `SELF` | No | No |
| `GET` | `/api/v1/execution/kill-switch/status` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/execution/kill-switch/activate` | `TRADER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/execution/kill-switch/reset` | `OPS_CHECKER`, `ADMIN` | Yes | Yes (different approver) |
| `POST` | `/api/v1/execution/orders` | `TRADER`, `OPS_MAKER`, `ADMIN` | Yes | Yes (on high notional) |
| `POST` | `/api/v1/execution/orders/{orderId}/fills` | `TRADER`, `OPS_MAKER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/execution/orders/{orderId}/cancel` | `TRADER`, `OPS_MAKER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/execution/orders/{orderId}/replace` | `TRADER`, `OPS_MAKER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/execution/schedule/almgren-chriss` | `TRADER`, `OPS_MAKER`, `ADMIN` | No | No |
| `GET` | `/api/v1/approvals/pending` | `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/approvals` | `OPS_MAKER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/approvals/{requestId}/decide` | `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | Yes |
| `GET` | `/api/v1/data-quality/conflicts/open` | `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/data-quality/ingest` | `OPS_MAKER`, `ADMIN` | No | No |
| `POST` | `/api/v1/data-quality/ingest-sftp` | `OPS_MAKER`, `ADMIN` | No | No |
| `POST` | `/api/v1/data-quality/conflicts/{conflictId}/resolve` | `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/data-quality/identifiers/symbol-change` | `OPS_MAKER`, `ADMIN` | No | No |
| `GET` | `/api/v1/data-quality/prices/{instrumentId}` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `GET` | `/api/v1/reconciliation/exceptions/open` | `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/reconciliation/confirmations` | `OPS_MAKER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/reconciliation/run` | `OPS_MAKER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/reconciliation/exceptions/{exceptionId}/decide` | `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | Yes |
| `POST` | `/api/v1/reconciliation/positions/reconcile` | `OPS_MAKER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/reconciliation/cash/reconcile` | `OPS_MAKER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/reconciliation/fail-model/train` | `OPS_MAKER`, `ADMIN` | No | No |
| `POST` | `/api/v1/risk/exposure` | `TRADER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/risk/var` | `TRADER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/risk/stress` | `TRADER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/risk/options/price` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/risk/options/implied-vol` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/risk/backtest` | `TRADER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/risk/overrides/request` | `TRADER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/risk/overrides/{requestId}/approve` | `COMPLIANCE_OFFICER`, `ADMIN` | Yes | Yes |
| `POST` | `/api/v1/surveillance/rules` | `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/surveillance/rules/{ruleVersionId}/approve` | `COMPLIANCE_OFFICER`, `ADMIN` | No | Yes |
| `POST` | `/api/v1/surveillance/events` | `TRADER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `POST` | `/api/v1/surveillance/scan` | `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/surveillance/cases/{caseId}/decide` | `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `GET` | `/api/v1/surveillance/metrics` | `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `GET` | `/api/v1/surveillance/reports` | `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/trades` | `TRADER`, `OPS_MAKER`, `ADMIN` | Yes | No |
| `GET` | `/api/v1/trades/{tradeId}` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `GET` | `/api/v1/trades/pnl` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `GET` | `/api/v1/positions/replay` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes | No |
| `GET` | `/api/v1/fx/convert` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `GET` | `/api/v1/stream/snapshot` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/stream/publish` | `TRADER`, `OPS_MAKER`, `ADMIN` | No | No |
| `GET/POST/PUT` | `/api/v1/workspace/**` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | Yes (per user) | No |
| `GET` | `/ws/stream` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `GET` | `/api/v1/execution/rfq` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/execution/rfq` | `TRADER`, `OPS_MAKER`, `ADMIN` | No | No |
| `GET` | `/api/v1/referencedata/screener` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/risk/rebalance` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/risk/what-if` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/chat/send` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `GET` | `/api/v1/chat/messages` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `GET` | `/api/v1/news` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/risk/fixed-income/analytics` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/referencedata/corporate-actions/split` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/ledger/nav` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `POST` | `/api/v1/webhooks/register` | `OPS_MAKER`, `ADMIN` | No | No |
| `GET` | `/api/v1/webhooks` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
| `GET` | `/api/v1/kb/search` | `TRADER`, `OPS_MAKER`, `OPS_CHECKER`, `COMPLIANCE_OFFICER`, `ADMIN` | No | No |
