package com.finops.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Import;

/**
 * Local development launcher using test classpath (H2 + Flyway + TestUserBootstrap) when PostgreSQL is unavailable.
 */
@Import(TestUserBootstrap.class)
public class LocalDevApplication {

    public static void main(String[] args) {
        System.setProperty("spring.profiles.active", "test");
        SpringApplication.run(new Class<?>[]{FinOpsPlatformApplication.class, TestUserBootstrap.class}, args);
    }
}
