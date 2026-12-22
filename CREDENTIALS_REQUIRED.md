# Required External Credentials & Secrets

Never commit real secrets or API keys to this repository. Copy `.env.example` to `.env` (gitignored) or inject these via your secret manager (Kubernetes Secrets / Vault / AWS KMS).

| Variable | Purpose | Required When |
|---|---|---|
| `FINOPS_DB_URL` | PostgreSQL JDBC URL | Running against PostgreSQL |
| `FINOPS_DB_USER` | PostgreSQL username | Running against PostgreSQL |
| `FINOPS_DB_PASSWORD` | PostgreSQL password | Running against PostgreSQL |
| `FINOPS_ENCRYPTION_KEY` | Base64-encoded 32-byte (256-bit) AES-GCM key for MFA secrets & sensitive fields | Using MFA or field encryption |
| `FINOPS_BOOTSTRAP_ADMIN_PASSWORD` | Initial BCrypt-hashed or bootstrap password for initial admin setup | First-time user provisioning only |
| `FINOPS_KAFKA_BOOTSTRAP_SERVERS` | Kafka broker list | `finops.connectors.kafka.enabled=true` |
| `FINOPS_CLICKHOUSE_URL` | ClickHouse HTTP endpoint | `finops.connectors.timeseries.enabled=true` |
| `FINOPS_SFTP_HOST` | SFTP custodian/broker host | SFTP connector enabled |
| `FINOPS_SFTP_PORT` | SFTP port (default `22`) | SFTP connector enabled |
| `FINOPS_SFTP_USER` | SFTP username | SFTP connector enabled |
| `FINOPS_SFTP_PASSWORD` | SFTP password (if not using SSH key) | SFTP password auth |
| `FINOPS_SFTP_PRIVATE_KEY_PATH` | Path to SSH private key for SFTP | SFTP key auth |

- `FINOPS_CLICKHOUSE_USER` / `FINOPS_CLICKHOUSE_PASSWORD`: ClickHouse HTTP authentication credentials for `ClickHouseTickStore` (`X-ClickHouse-User` / `X-ClickHouse-Key`).
- `FINOPS_MARKET_FEED_API_KEY` / `FINOPS_NEWS_FEED_API_KEY`: External third-party market, fundamental, and news wire feed credentials.
