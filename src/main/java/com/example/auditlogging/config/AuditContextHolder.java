package com.example.auditlogging.config;

/**
 * Thread-local store for the current auditor (acting user).
 *
 * Per-request lifecycle:
 *   1. AuditContextFilter reads the X-User-Name HTTP header and calls setCurrentAuditor().
 *   2. AuditAwareImpl calls getCurrentAuditor() so Spring Data JPA can populate
 *      @CreatedBy / @LastModifiedBy on every entity save.
 *   3. UserServiceImpl also calls getCurrentAuditor() when writing AuditLog rows.
 *   4. AuditContextFilter clears the value in its finally block (no leaks between requests).
 *
 * Using a ThreadLocal guarantees isolation in multi-threaded servlet containers.
 */
public final class AuditContextHolder {

    private static final ThreadLocal<String> CURRENT_AUDITOR = new ThreadLocal<>();

    private AuditContextHolder() {}

    public static void setCurrentAuditor(String auditor) {
        CURRENT_AUDITOR.set(auditor);
    }

    public static String getCurrentAuditor() {
        String auditor = CURRENT_AUDITOR.get();
        return (auditor != null && !auditor.isBlank()) ? auditor : "system";
    }

    public static void clear() {
        CURRENT_AUDITOR.remove();
    }
}
