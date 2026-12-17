package com.finops.platform.workflow;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, String> {

    List<ApprovalRequest> findByStatusOrderByTimestampRecordedTimeAsc(ApprovalStatus status);

    List<ApprovalRequest> findByTenantIdAndStatusOrderByTimestampRecordedTimeAsc(String tenantId, ApprovalStatus status);
}
