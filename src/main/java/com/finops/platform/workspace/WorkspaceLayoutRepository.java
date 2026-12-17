package com.finops.platform.workspace;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkspaceLayoutRepository extends JpaRepository<WorkspaceLayout, String> {
    Optional<WorkspaceLayout> findByTenantIdAndUsername(String tenantId, String username);
}
