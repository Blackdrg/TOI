package com.finops.platform.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DividendEntitlementRepository extends JpaRepository<DividendEntitlement, String> {
}
