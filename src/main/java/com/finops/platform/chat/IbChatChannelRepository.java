package com.finops.platform.chat;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IbChatChannelRepository extends JpaRepository<IbChatChannel, String> {
    List<IbChatChannel> findByTenantIdOrderByCreatedAtAsc(String tenantId);
    Optional<IbChatChannel> findByChannelIdAndTenantId(String channelId, String tenantId);
}
