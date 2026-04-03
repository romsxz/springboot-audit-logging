package com.example.auditlogging.dto;

import com.example.auditlogging.enums.AuditAction;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Audit log entry showing a single state-change event")
public class AuditLogResponse {

    @Schema(description = "Audit log record ID", example = "42")
    private Long id;

    @Schema(description = "Domain entity that was changed", example = "User")
    private String entityName;

    @Schema(description = "Primary key of the affected entity", example = "7")
    private Long entityId;

    @Schema(description = "Type of change performed", example = "UPDATE")
    private AuditAction action;

    @Schema(description = "Principal who performed the change", example = "hr-manager")
    private String changedBy;

    @Schema(description = "Exact timestamp of the change")
    private LocalDateTime changedAt;

    @Schema(description = "JSON snapshot of the entity BEFORE the change (null for CREATE)")
    private String oldValue;

    @Schema(description = "JSON snapshot of the entity AFTER the change (null for DELETE)")
    private String newValue;

    @Schema(description = "Human-readable description of what changed",
            example = "User status changed from ACTIVE to SUSPENDED for user: johndoe")
    private String description;
}
