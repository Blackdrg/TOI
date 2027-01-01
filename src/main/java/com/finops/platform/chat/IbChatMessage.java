package com.finops.platform.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ib_chat_messages")
public class IbChatMessage {

    @Id
    @Column(name = "message_id", length = 64)
    private String messageId;

    @Column(name = "channel_id", nullable = false, length = 64)
    private String channelId;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "sender_id", nullable = false, length = 64)
    private String senderId;

    @Column(name = "body", nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "ticker_tag", length = 32)
    private String tickerTag;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IbChatMessage() {}

    public IbChatMessage(String channelId, String tenantId, String senderId, String body, String tickerTag) {
        this.messageId = "MSG-" + UUID.randomUUID();
        this.channelId = channelId;
        this.tenantId = tenantId;
        this.senderId = senderId;
        this.body = body;
        this.tickerTag = tickerTag;
        this.createdAt = Instant.now();
    }

    public String getMessageId() { return messageId; }
    public String getChannelId() { return channelId; }
    public String getTenantId() { return tenantId; }
    public String getSenderId() { return senderId; }
    public String getBody() { return body; }
    public String getTickerTag() { return tickerTag; }
    public Instant getCreatedAt() { return createdAt; }
}
