package com.finops.platform.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ib_chat_channels")
public class IbChatChannel {

    @Id
    @Column(name = "channel_id", length = 64)
    private String channelId;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "channel_type", nullable = false, length = 32)
    private String channelType;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IbChatChannel() {}

    public IbChatChannel(String tenantId, String name, String channelType, String createdBy) {
        this.channelId = "CH-" + UUID.randomUUID();
        this.tenantId = tenantId;
        this.name = name;
        this.channelType = channelType != null ? channelType : "DESK";
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }

    public String getChannelId() { return channelId; }
    public String getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getChannelType() { return channelType; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
