package com.finops.platform.workspace;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserCommandHistoryRepository extends JpaRepository<UserCommandHistory, Long> {
    List<UserCommandHistory> findTop50ByTenantIdAndUsernameOrderByExecutedAtDesc(String tenantId, String username);
}
