package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.audit.AuditLogService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Tag("postgres")
@Testcontainers
@SpringBootTest
class PostgresContainerIT {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired
    private AuditLogService auditLogService;

    @Test
    void flywayV1ThroughV7MigrateAndAuditChainVerifiesOnRealPostgres17() {
        auditLogService.record("pg-smoke", "SMOKE_TEST", "SYSTEM", "1", "ok", java.time.Instant.now());
        var result = auditLogService.verifyChain();
        assertThat(result.valid()).isTrue();
    }
}
