package com.example.auditlogging.config;

import com.example.auditlogging.dto.UserRequest;
import com.example.auditlogging.enums.UserStatus;
import com.example.auditlogging.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Seeds sample data on application startup so Swagger UI is immediately usable.
 * Runs on all profiles except "test".
 */
@Slf4j
@Component
@Profile("!test")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserService userService;

    @Override
    public void run(String... args) {
        log.info("Seeding demo data...");
        AuditContextHolder.setCurrentAuditor("system-init");

        try {
            userService.createUser(UserRequest.builder()
                    .firstName("Alice").lastName("Admin")
                    .email("alice.admin@example.com").username("alice")
                    .department("Administration").build());

            userService.createUser(UserRequest.builder()
                    .firstName("Bob").lastName("Developer")
                    .email("bob.dev@example.com").username("bobdev")
                    .department("Engineering").build());

            userService.createUser(UserRequest.builder()
                    .firstName("Carol").lastName("Manager")
                    .email("carol.mgr@example.com").username("carolmgr")
                    .department("HR").build());

            // Demonstrate an update
            userService.updateUser(2L, UserRequest.builder()
                    .firstName("Bob").lastName("Developer")
                    .email("bob.dev@example.com").username("bobdev")
                    .department("Platform Engineering").build());

            // Demonstrate a status change
            userService.updateUserStatus(3L, UserStatus.INACTIVE);

            log.info("Demo data seeded successfully. {} users created.", 3);
        } finally {
            AuditContextHolder.clear();
        }
    }
}
