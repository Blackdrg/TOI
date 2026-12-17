package com.finops.platform.execution;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantKillSwitchRepository extends JpaRepository<TenantKillSwitch, String> {
}
