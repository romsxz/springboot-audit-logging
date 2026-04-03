package com.example.auditlogging.controller;

import com.example.auditlogging.dto.ApiResponse;
import com.example.auditlogging.dto.AuditLogResponse;
import com.example.auditlogging.dto.UserRequest;
import com.example.auditlogging.dto.UserResponse;
import com.example.auditlogging.enums.UserStatus;
import com.example.auditlogging.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "User Management", description = "CRUD operations for users with full audit trail")
public class UserController {

    private final UserService userService;

    // ─── CREATE ──────────────────────────────────────────────────────────────

    @PostMapping
    @Operation(
            summary = "Create user",
            description = "Creates a new active user account. Pass `X-User-Name` header to identify the actor.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "User created"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation error"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Email or username already exists")
    })
    public ResponseEntity<ApiResponse<UserResponse>> createUser(
            @Valid @RequestBody UserRequest request) {

        UserResponse response = userService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User created successfully", response));
    }

    // ─── READ ────────────────────────────────────────────────────────────────

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID", description = "Returns user details including audit metadata (createdBy, updatedBy, etc.)")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "User found"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("User retrieved successfully", userService.getUserById(id)));
    }

    @GetMapping
    @Operation(summary = "Get all users", description = "Returns all users with their audit information")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAllUsers() {
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", userService.getAllUsers()));
    }

    @GetMapping("/status/{status}")
    @Operation(summary = "Get users by status", description = "Filters users by account status: ACTIVE | INACTIVE | SUSPENDED | DELETED")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getUsersByStatus(@PathVariable UserStatus status) {
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", userService.getUsersByStatus(status)));
    }

    // ─── UPDATE ──────────────────────────────────────────────────────────────

    @PutMapping("/{id}")
    @Operation(
            summary = "Update user",
            description = "Replaces all editable fields. Records old → new diff in the audit log.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "User updated"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "User not found"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Email or username conflict")
    })
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UserRequest request) {

        return ResponseEntity.ok(ApiResponse.success("User updated successfully", userService.updateUser(id, request)));
    }

    @PatchMapping("/{id}/status")
    @Operation(
            summary = "Update user status",
            description = "Changes account status (ACTIVE / INACTIVE / SUSPENDED / DELETED). Writes a dedicated audit entry.")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserStatus(
            @PathVariable Long id,
            @RequestParam UserStatus status) {

        return ResponseEntity.ok(ApiResponse.success("User status updated successfully",
                userService.updateUserStatus(id, status)));
    }

    // ─── DELETE ──────────────────────────────────────────────────────────────

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Delete user",
            description = "Permanently removes the user. A final audit log entry (with the last known state) is preserved.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "User deleted"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success("User deleted successfully", null));
    }

    // ─── AUDIT LOGS ──────────────────────────────────────────────────────────

    @GetMapping("/{id}/audit-logs")
    @Operation(
            summary = "Get audit logs for a user",
            description = "Returns the complete, time-ordered audit trail for a specific user.")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getUserAuditLogs(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved successfully",
                userService.getUserAuditLogs(id)));
    }

    @GetMapping("/audit-logs")
    @Operation(
            summary = "Get all audit logs",
            description = "Returns every audit log entry across all users, sorted newest first.")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getAllAuditLogs() {
        return ResponseEntity.ok(ApiResponse.success("All audit logs retrieved successfully",
                userService.getAllAuditLogs()));
    }
}
