CREATE TABLE IF NOT EXISTS ib_chat_channels (
    channel_id VARCHAR(64) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    channel_type VARCHAR(32) NOT NULL DEFAULT 'DESK',
    created_by VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ib_chat_channels_tenant ON ib_chat_channels(tenant_id);

CREATE TABLE IF NOT EXISTS ib_chat_messages (
    message_id VARCHAR(64) PRIMARY KEY,
    channel_id VARCHAR(64) NOT NULL REFERENCES ib_chat_channels(channel_id) ON DELETE CASCADE,
    tenant_id VARCHAR(64) NOT NULL,
    sender_id VARCHAR(64) NOT NULL,
    body TEXT NOT NULL,
    ticker_tag VARCHAR(32),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ib_chat_messages_channel_created ON ib_chat_messages(channel_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ib_chat_messages_tenant ON ib_chat_messages(tenant_id);
