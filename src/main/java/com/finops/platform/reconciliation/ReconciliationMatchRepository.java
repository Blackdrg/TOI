package com.finops.platform.reconciliation;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationMatchRepository extends JpaRepository<ReconciliationMatch, String> {
}
