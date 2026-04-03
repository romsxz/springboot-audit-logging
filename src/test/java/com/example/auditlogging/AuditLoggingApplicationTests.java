package com.example.auditlogging;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Application Context – Smoke Test")
class AuditLoggingApplicationTests {

    @Test
    @DisplayName("Spring context loads successfully")
    void contextLoads() {
        // Verifies that all beans wire up correctly, JPA auditing is enabled,
        // H2 schema is created, and the application starts without errors.
    }
}
