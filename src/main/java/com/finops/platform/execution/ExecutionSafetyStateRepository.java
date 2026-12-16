package com.finops.platform.execution;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ExecutionSafetyStateRepository extends JpaRepository<ExecutionSafetyState, Integer> {
}
