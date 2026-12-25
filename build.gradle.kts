plugins {
    java
    id("org.springframework.boot") version "4.1.3"
    id("io.spring.dependency-management") version "1.1.7"
    id("org.cyclonedx.bom") version "2.3.0"
}

group = "com.finops"
version = "0.1.0-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

configurations.all {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.apache.tomcat.embed") {
            useVersion("11.0.29")
        }
    }
}

dependencies {
    // Core Spring Boot
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-websocket")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.8")

    // Database & Migrations
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    // Structured JSON logging (logback)
    implementation("net.logstash.logback:logstash-logback-encoder:9.0")

    // Low-latency order ring buffer
    implementation("com.lmax:disruptor:4.0.0")

    // Messaging & FIX connectivity
    implementation("org.springframework.kafka:spring-kafka")
    implementation("org.quickfixj:quickfixj-core:2.3.2")
    implementation("org.quickfixj:quickfixj-messages-fix44:2.3.2")
    implementation("org.apache.sshd:sshd-sftp:2.20.1")

    // Testing
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")
    testImplementation("net.jqwik:jqwik:1.10.2")
    testImplementation("org.testcontainers:junit-jupiter:1.21.4")
    testImplementation("org.testcontainers:postgresql:1.21.4")
    testImplementation("org.testcontainers:kafka:1.21.4")
    testImplementation("org.testcontainers:clickhouse:1.21.4")
    testRuntimeOnly("com.h2database:h2")

    constraints {
        implementation("at.yawk.lz4:lz4-java:1.11.4") {
            because("Fix GHSA-343h-94h5-c4wr, GHSA-gm45-99xc-r7wv, GHSA-mcr4-qmvw-px4g")
        }
        implementation("org.apache.mina:mina-core:2.2.8") {
            because("Fix GHSA-8297-v2rf-2p32, GHSA-995c-6rp3-4m4x, GHSA-f2wh-grmh-r6jm, GHSA-v3pr-hxpr-mfm8, GHSA-vf5j-865m-mq7c")
        }
        implementation("org.xerial.snappy:snappy-java:1.1.10.9") {
            because("Fix GHSA-gwq9-9ffj-mvrv, GHSA-q233-g92q-qxp6, GHSA-xqrx-qh46-34m7")
        }
    }
}

tasks.withType<Test> {
    useJUnitPlatform {
        excludeTags("postgres", "containers")
    }
    testLogging {
        events("passed", "skipped", "failed")
    }
}

tasks.register<Test>("postgresTest") {
    useJUnitPlatform {
        includeTags("postgres")
    }
    testLogging {
        events("passed", "skipped", "failed")
    }
}

tasks.register<Test>("containerTest") {
    description = "Runs container-backed integration tests (*IT)."
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform {
        excludeTags = mutableSetOf()
        includeTags("postgres", "containers")
    }
    include("**/*IT.class")
    filter {
        isFailOnNoMatchingTests = true
    }
    testLogging {
        events("passed", "skipped", "failed")
    }
}
