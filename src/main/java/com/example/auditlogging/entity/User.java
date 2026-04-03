package com.example.auditlogging.entity;

import com.example.auditlogging.enums.UserStatus;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;

/**
 * User entity with full JPA auditing support inherited from BaseAuditEntity.
 *
 * Every save/update automatically records:
 *   - WHO performed the action (createdBy / updatedBy)
 *   - WHEN the action occurred (createdAt / updatedAt)
 *
 * A separate AuditLog record is created by UserServiceImpl to capture
 * the old and new state (before/after diff) for a complete audit trail.
 */
@Entity
@Table(name = "users", indexes = {
        @Index(name = "idx_user_email",    columnList = "email",    unique = true),
        @Index(name = "idx_user_username", columnList = "username", unique = true),
        @Index(name = "idx_user_status",   columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class User extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "username", nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "department", length = 100)
    private String department;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private UserStatus status = UserStatus.ACTIVE;
}
