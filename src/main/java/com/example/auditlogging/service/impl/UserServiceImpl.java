package com.example.auditlogging.service.impl;

import com.example.auditlogging.config.AuditContextHolder;
import com.example.auditlogging.dto.AuditLogResponse;
import com.example.auditlogging.dto.UserRequest;
import com.example.auditlogging.dto.UserResponse;
import com.example.auditlogging.entity.AuditLog;
import com.example.auditlogging.entity.User;
import com.example.auditlogging.enums.AuditAction;
import com.example.auditlogging.enums.UserStatus;
import com.example.auditlogging.exception.DuplicateResourceException;
import com.example.auditlogging.exception.UserNotFoundException;
import com.example.auditlogging.repository.AuditLogRepository;
import com.example.auditlogging.repository.UserRepository;
import com.example.auditlogging.service.UserService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Core service implementing the dual-layer audit strategy:
 *
 * Layer 1 – JPA Entity Auditing (BaseAuditEntity)
 *   Spring Data JPA automatically stamps createdAt / updatedAt / createdBy / updatedBy
 *   on every INSERT and UPDATE without any manual code.
 *
 * Layer 2 – Explicit AuditLog table
 *   Before each mutating operation the service captures the "old state" (JSON snapshot),
 *   performs the change, then writes an AuditLog row containing both old and new state.
 *   This gives a full before/after diff for every change.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository    userRepository;
    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper      objectMapper;

    // ─── CREATE ──────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public UserResponse createUser(UserRequest request) {
        log.info("Creating user: email={}", request.getEmail());

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Email already in use: " + request.getEmail());
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new DuplicateResourceException("Username already taken: " + request.getUsername());
        }

        User user = User.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .username(request.getUsername())
                .department(request.getDepartment())
                .status(UserStatus.ACTIVE)
                .build();

        user = userRepository.save(user);

        saveAuditLog(user.getId(), "User", AuditAction.CREATE, null, toJson(user),
                "User account created: " + user.getUsername());

        log.info("User created successfully: id={}", user.getId());
        return toUserResponse(user);
    }

    // ─── READ ────────────────────────────────────────────────────────────────

    @Override
    public UserResponse getUserById(Long id) {
        return toUserResponse(findUserOrThrow(id));
    }

    @Override
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toUserResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<UserResponse> getUsersByStatus(UserStatus status) {
        return userRepository.findByStatus(status).stream()
                .map(this::toUserResponse)
                .collect(Collectors.toList());
    }

    // ─── UPDATE ──────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public UserResponse updateUser(Long id, UserRequest request) {
        log.info("Updating user: id={}", id);

        User user = findUserOrThrow(id);

        if (!user.getEmail().equals(request.getEmail())
                && userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Email already in use: " + request.getEmail());
        }
        if (!user.getUsername().equals(request.getUsername())
                && userRepository.existsByUsername(request.getUsername())) {
            throw new DuplicateResourceException("Username already taken: " + request.getUsername());
        }

        String oldValue = toJson(user);

        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail());
        user.setUsername(request.getUsername());
        user.setDepartment(request.getDepartment());

        user = userRepository.save(user);

        saveAuditLog(user.getId(), "User", AuditAction.UPDATE, oldValue, toJson(user),
                "User profile updated: " + user.getUsername());

        log.info("User updated successfully: id={}", id);
        return toUserResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateUserStatus(Long id, UserStatus newStatus) {
        log.info("Updating status: id={}, newStatus={}", id, newStatus);

        User user       = findUserOrThrow(id);
        String oldValue  = toJson(user);
        UserStatus prev  = user.getStatus();

        user.setStatus(newStatus);
        user = userRepository.save(user);

        saveAuditLog(user.getId(), "User", AuditAction.UPDATE, oldValue, toJson(user),
                String.format("Status changed from %s to %s for user: %s", prev, newStatus, user.getUsername()));

        return toUserResponse(user);
    }

    // ─── DELETE ──────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public void deleteUser(Long id) {
        log.info("Deleting user: id={}", id);

        User user     = findUserOrThrow(id);
        String snapshot = toJson(user);

        userRepository.delete(user);

        saveAuditLog(id, "User", AuditAction.DELETE, snapshot, null,
                "User account permanently deleted: " + user.getUsername());

        log.info("User deleted: id={}", id);
    }

    // ─── AUDIT LOGS ──────────────────────────────────────────────────────────

    @Override
    public List<AuditLogResponse> getUserAuditLogs(Long userId) {
        return auditLogRepository
                .findByEntityIdAndEntityNameOrderByChangedAtDesc(userId, "User")
                .stream()
                .map(this::toAuditLogResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<AuditLogResponse> getAllAuditLogs() {
        return auditLogRepository.findAllByOrderByChangedAtDesc()
                .stream()
                .map(this::toAuditLogResponse)
                .collect(Collectors.toList());
    }

    // ─── PRIVATE HELPERS ─────────────────────────────────────────────────────

    private User findUserOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    private void saveAuditLog(Long entityId, String entityName, AuditAction action,
                               String oldValue, String newValue, String description) {
        AuditLog log = AuditLog.builder()
                .entityName(entityName)
                .entityId(entityId)
                .action(action)
                .changedBy(AuditContextHolder.getCurrentAuditor())
                .changedAt(LocalDateTime.now())
                .oldValue(oldValue)
                .newValue(newValue)
                .description(description)
                .build();

        auditLogRepository.save(log);
        UserServiceImpl.log.debug("Audit log written – entity={}, id={}, action={}", entityName, entityId, action);
    }

    private String toJson(Object object) {
        try {
            return objectMapper.writeValueAsString(object);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize object to JSON", e);
            return "{}";
        }
    }

    private UserResponse toUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .username(user.getUsername())
                .department(user.getDepartment())
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .createdBy(user.getCreatedBy())
                .updatedBy(user.getUpdatedBy())
                .build();
    }

    private AuditLogResponse toAuditLogResponse(AuditLog auditLog) {
        return AuditLogResponse.builder()
                .id(auditLog.getId())
                .entityName(auditLog.getEntityName())
                .entityId(auditLog.getEntityId())
                .action(auditLog.getAction())
                .changedBy(auditLog.getChangedBy())
                .changedAt(auditLog.getChangedAt())
                .oldValue(auditLog.getOldValue())
                .newValue(auditLog.getNewValue())
                .description(auditLog.getDescription())
                .build();
    }
}
