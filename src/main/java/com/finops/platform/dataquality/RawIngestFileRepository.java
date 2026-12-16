package com.finops.platform.dataquality;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RawIngestFileRepository extends JpaRepository<RawIngestFile, String> {
}
