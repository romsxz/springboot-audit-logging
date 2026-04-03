package com.example.auditlogging.service;

import com.example.auditlogging.dto.AuditLogResponse;
import com.example.auditlogging.dto.UserRequest;
import com.example.auditlogging.dto.UserResponse;
import com.example.auditlogging.enums.UserStatus;

import java.util.List;

public interface UserService {

    UserResponse createUser(UserRequest request);

    UserResponse updateUser(Long id, UserRequest request);

    UserResponse getUserById(Long id);

    List<UserResponse> getAllUsers();

    List<UserResponse> getUsersByStatus(UserStatus status);

    UserResponse updateUserStatus(Long id, UserStatus status);

    void deleteUser(Long id);

    List<AuditLogResponse> getUserAuditLogs(Long userId);

    List<AuditLogResponse> getAllAuditLogs();
}
