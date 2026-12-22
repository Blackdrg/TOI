ALTER TABLE platform_users
    ADD COLUMN IF NOT EXISTS mfa_failure_count INT NOT NULL DEFAULT 0;

ALTER TABLE platform_users
    ADD COLUMN IF NOT EXISTS mfa_locked_until TIMESTAMP NULL;

ALTER TABLE platform_users
    ADD COLUMN IF NOT EXISTS last_totp_step BIGINT NULL;
