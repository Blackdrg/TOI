package com.finops.platform.chat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IbChatMessageRepository extends JpaRepository<IbChatMessage, String> {
    Page<IbChatMessage> findByChannelIdAndTenantIdOrderByCreatedAtDesc(
            String channelId, String tenantId, Pageable pageable);
}
