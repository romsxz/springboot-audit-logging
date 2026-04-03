package com.example.auditlogging.dto;

import com.example.auditlogging.enums.UserStatus;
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
@Schema(description = "User details including JPA audit metadata")
public class UserResponse {

    @Schema(description = "User's unique ID", example = "1")
    private Long id;

    @Schema(description = "First name", example = "John")
    private String firstName;

    @Schema(description = "Last name", example = "Doe")
    private String lastName;

    @Schema(description = "Email address", example = "john.doe@example.com")
    private String email;

    @Schema(description = "Unique username", example = "johndoe")
    private String username;

    @Schema(description = "Department", example = "Engineering")
    private String department;

    @Schema(description = "Account status")
    private UserStatus status;

    // ── Audit Fields ──────────────────────────────────────────────────────────

    @Schema(description = "Timestamp the record was first created")
    private LocalDateTime createdAt;

    @Schema(description = "Timestamp of the most recent update")
    private LocalDateTime updatedAt;

    @Schema(description = "Principal who created the record", example = "admin")
    private String createdBy;

    @Schema(description = "Principal who last modified the record", example = "hr-manager")
    private String updatedBy;
}
