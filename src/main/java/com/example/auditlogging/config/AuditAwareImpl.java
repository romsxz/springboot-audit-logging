package com.example.auditlogging.config;

import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Provides the current auditor's name to Spring Data JPA.
 *
 * Referenced by @EnableJpaAuditing(auditorAwareRef = "auditAwareImpl") in
 * AuditLoggingApplication.  Spring calls getCurrentAuditor() before every
 * INSERT / UPDATE to populate @CreatedBy and @LastModifiedBy fields.
 */
@Component("auditAwareImpl")
public class AuditAwareImpl implements AuditorAware<String> {

    @Override
    public Optional<String> getCurrentAuditor() {
        return Optional.of(AuditContextHolder.getCurrentAuditor());
    }
}
