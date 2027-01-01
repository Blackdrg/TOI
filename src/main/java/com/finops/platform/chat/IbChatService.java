package com.finops.platform.chat;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.PageResult;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistent Institutional IB Chat Service (SEC-02).
 *
 * <p>Enforces tenant isolation on channels and messages, persists message history, and records
 * compliance audit trail entries for every sent message.
 */
@Service
public class IbChatService {

    private final IbChatChannelRepository channelRepository;
    private final IbChatMessageRepository messageRepository;
    private final AuditLogService auditLogService;

    public IbChatService(
            IbChatChannelRepository channelRepository,
            IbChatMessageRepository messageRepository,
            AuditLogService auditLogService) {
        this.channelRepository = channelRepository;
        this.messageRepository = messageRepository;
        this.auditLogService = auditLogService;
    }

    public List<IbChatChannel> listChannels(String tenantId) {
        return channelRepository.findByTenantIdOrderByCreatedAtAsc(tenantId);
    }

    @Transactional
    public IbChatChannel createChannel(String tenantId, String name, String channelType, String actor) {
        IbChatChannel channel = channelRepository.save(new IbChatChannel(tenantId, name, channelType, actor));
        auditLogService.record(
                actor,
                "IB_CHAT_CHANNEL_CREATED",
                "IB_CHAT_CHANNEL",
                channel.getChannelId(),
                "tenant=" + tenantId + "|name=" + name,
                Instant.now());
        return channel;
    }

    public PageResult<IbChatMessage> getMessages(String tenantId, String channelId, Pageable pageable) {
        channelRepository.findByChannelIdAndTenantId(channelId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Channel not found or access denied: " + channelId));
        return PageResult.from(
                messageRepository.findByChannelIdAndTenantIdOrderByCreatedAtDesc(channelId, tenantId, pageable));
    }

    @Transactional
    public IbChatMessage sendMessage(
            String tenantId, String channelId, String senderId, String body, String tickerTag) {
        channelRepository.findByChannelIdAndTenantId(channelId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Channel not found or access denied: " + channelId));
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("Message body cannot be blank");
        }
        IbChatMessage message = messageRepository.save(
                new IbChatMessage(channelId, tenantId, senderId, body.trim(), tickerTag));
        auditLogService.record(
                senderId,
                "IB_CHAT_MESSAGE_SENT",
                "IB_CHAT_MESSAGE",
                message.getMessageId(),
                "tenant=" + tenantId + "|channel=" + channelId + (tickerTag != null ? "|ticker=" + tickerTag : ""),
                Instant.now());
        return message;
    }
}
