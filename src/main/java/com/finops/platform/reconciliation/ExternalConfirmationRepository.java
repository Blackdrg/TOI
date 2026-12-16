package com.finops.platform.reconciliation;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExternalConfirmationRepository extends JpaRepository<ExternalConfirmation, String> {

    List<ExternalConfirmation> findByMatchStatus(MatchStatus status);
}
