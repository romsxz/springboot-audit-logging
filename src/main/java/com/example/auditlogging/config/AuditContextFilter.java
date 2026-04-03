package com.example.auditlogging.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Servlet filter that extracts the acting user from the X-User-Name header
 * and stores it in AuditContextHolder for the duration of the request.
 *
 * This is the single point where "who is doing this?" is resolved.
 * In a secured application this would instead read from the SecurityContext
 * (e.g. SecurityContextHolder.getContext().getAuthentication().getName()).
 *
 * The finally block guarantees the ThreadLocal is always cleared, preventing
 * value leakage between requests in thread-pooled servlet containers.
 */
@Slf4j
@Component
public class AuditContextFilter extends OncePerRequestFilter {

    public static final String AUDIT_USER_HEADER = "X-User-Name";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String userName = request.getHeader(AUDIT_USER_HEADER);
            String auditor  = (userName != null && !userName.isBlank()) ? userName : "system";
            AuditContextHolder.setCurrentAuditor(auditor);
            log.debug("Audit context set to: {}", auditor);
            filterChain.doFilter(request, response);
        } finally {
            AuditContextHolder.clear();
        }
    }
}
