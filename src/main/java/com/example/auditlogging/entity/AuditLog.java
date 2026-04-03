package com.example.auditlogging.entity;

import com.example.auditlogging.enums.AuditAction;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Dedicated audit log table capturing every state change for audited entities.
 *
 * Each row represents one event (CREATE / UPDATE / DELETE) and stores:
 *  - entityName  : which domain object was changed (e.g. "User")
 *  - entityId    : the PK of the affected row
 *  - action      : CREATE | UPDATE | DELETE
 *  - changedBy   : the principal who made the change (from X-User-Name header)
 *  - changedAt   : exact timestamp of the change
 *  - oldValue    : JSON snapshot of the entity BEFORE the change
 *  - newValue    : JSON snapshot of the entity AFTER the change
 *  - description : human-readable summary of what changed
 *
 * This table is the authoritative audit trail and should be treated as
 * append-only (no updates or deletes allowed in production).
 */
@Entity
@Table(name = "audit_logs", indexes = {
        @Index(name = "idx_audit_entity",     columnList = "entity_name, entity_id"),
        @Index(name = "idx_audit_changed_at", columnList = "changed_at"),
        @Index(name = "idx_audit_changed_by", columnList = "changed_by"),
        @Index(name = "idx_audit_action",     columnList = "action")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entity_name", nullable = false, length = 100)
    private String entityName;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 20)
    private AuditAction action;

    @Column(name = "changed_by", nullable = false, length = 100)
    private String changedBy;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;

    /** Full JSON of the entity state before the change (null for CREATE). */
    @Column(name = "old_value", columnDefinition = "TEXT")
    private String oldValue;

    /** Full JSON of the entity state after the change (null for DELETE). */
    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "description", length = 500)
    private String description;
}
