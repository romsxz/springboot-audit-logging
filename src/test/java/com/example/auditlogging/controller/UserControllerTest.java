package com.example.auditlogging.controller;

import com.example.auditlogging.dto.AuditLogResponse;
import com.example.auditlogging.dto.UserRequest;
import com.example.auditlogging.dto.UserResponse;
import com.example.auditlogging.enums.AuditAction;
import com.example.auditlogging.enums.UserStatus;
import com.example.auditlogging.exception.DuplicateResourceException;
import com.example.auditlogging.exception.GlobalExceptionHandler;
import com.example.auditlogging.exception.UserNotFoundException;
import com.example.auditlogging.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserController – Unit Tests")
class UserControllerTest {

    private MockMvc     mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private UserService userService;

    @InjectMocks
    private UserController userController;

    private UserResponse  testUserResponse;
    private UserRequest   validRequest;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(userController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        testUserResponse = UserResponse.builder()
                .id(1L)
                .firstName("John").lastName("Doe")
                .email("john.doe@example.com").username("johndoe")
                .department("Engineering")
                .status(UserStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .createdBy("admin")
                .build();

        validRequest = UserRequest.builder()
                .firstName("John").lastName("Doe")
                .email("john.doe@example.com").username("johndoe")
                .department("Engineering")
                .build();
    }

    // ── POST /api/v1/users ────────────────────────────────────────────────────

    @Nested
    @DisplayName("POST /api/v1/users")
    class CreateUser {

        @Test
        @DisplayName("should return 201 and user payload on success")
        void success() throws Exception {
            when(userService.createUser(any(UserRequest.class))).thenReturn(testUserResponse);

            mockMvc.perform(post("/api/v1/users")
                            .header("X-User-Name", "admin")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(validRequest)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("success"))
                    .andExpect(jsonPath("$.data.firstName").value("John"))
                    .andExpect(jsonPath("$.data.email").value("john.doe@example.com"))
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"));

            verify(userService).createUser(any(UserRequest.class));
        }

        @Test
        @DisplayName("should return 400 when validation fails")
        void validationFailure() throws Exception {
            UserRequest bad = UserRequest.builder()
                    .firstName("")           // blank → invalid
                    .lastName("Doe")
                    .email("not-an-email")   // invalid email
                    .username("jo")          // too short
                    .build();

            mockMvc.perform(post("/api/v1/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(bad)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value("error"))
                    .andExpect(jsonPath("$.message").value("Validation failed"));
        }

        @Test
        @DisplayName("should return 409 when email already exists")
        void conflictEmail() throws Exception {
            when(userService.createUser(any())).thenThrow(
                    new DuplicateResourceException("Email already in use: john.doe@example.com"));

            mockMvc.perform(post("/api/v1/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(validRequest)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value("error"))
                    .andExpect(jsonPath("$.message").value("Email already in use: john.doe@example.com"));
        }
    }

    // ── GET /api/v1/users/{id} ───────────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/users/{id}")
    class GetUserById {

        @Test
        @DisplayName("should return 200 and user")
        void success() throws Exception {
            when(userService.getUserById(1L)).thenReturn(testUserResponse);

            mockMvc.perform(get("/api/v1/users/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("success"))
                    .andExpect(jsonPath("$.data.id").value(1))
                    .andExpect(jsonPath("$.data.username").value("johndoe"));
        }

        @Test
        @DisplayName("should return 404 when not found")
        void notFound() throws Exception {
            when(userService.getUserById(99L)).thenThrow(new UserNotFoundException(99L));

            mockMvc.perform(get("/api/v1/users/99"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value("error"))
                    .andExpect(jsonPath("$.message").value("User not found with id: 99"));
        }
    }

    // ── GET /api/v1/users ────────────────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/users")
    class GetAllUsers {

        @Test
        @DisplayName("should return 200 and list of users")
        void success() throws Exception {
            UserResponse user2 = UserResponse.builder().id(2L).firstName("Jane").lastName("Smith")
                    .email("jane@example.com").username("janesmith").status(UserStatus.ACTIVE).build();

            when(userService.getAllUsers()).thenReturn(Arrays.asList(testUserResponse, user2));

            mockMvc.perform(get("/api/v1/users"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(2));
        }
    }

    // ── GET /api/v1/users/status/{status} ───────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/users/status/{status}")
    class GetUsersByStatus {

        @Test
        @DisplayName("should return users matching the given status")
        void success() throws Exception {
            when(userService.getUsersByStatus(UserStatus.ACTIVE)).thenReturn(List.of(testUserResponse));

            mockMvc.perform(get("/api/v1/users/status/ACTIVE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].status").value("ACTIVE"));
        }
    }

    // ── PUT /api/v1/users/{id} ───────────────────────────────────────────────

    @Nested
    @DisplayName("PUT /api/v1/users/{id}")
    class UpdateUser {

        @Test
        @DisplayName("should return 200 and updated user")
        void success() throws Exception {
            UserResponse updated = UserResponse.builder().id(1L).firstName("Johnny").lastName("Doe")
                    .email("john.doe@example.com").username("johndoe")
                    .department("Platform Engineering").status(UserStatus.ACTIVE)
                    .updatedBy("admin").build();

            when(userService.updateUser(eq(1L), any(UserRequest.class))).thenReturn(updated);

            UserRequest req = UserRequest.builder().firstName("Johnny").lastName("Doe")
                    .email("john.doe@example.com").username("johndoe")
                    .department("Platform Engineering").build();

            mockMvc.perform(put("/api/v1/users/1")
                            .header("X-User-Name", "admin")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.firstName").value("Johnny"))
                    .andExpect(jsonPath("$.data.department").value("Platform Engineering"));
        }

        @Test
        @DisplayName("should return 404 when user not found")
        void notFound() throws Exception {
            when(userService.updateUser(eq(99L), any())).thenThrow(new UserNotFoundException(99L));

            mockMvc.perform(put("/api/v1/users/99")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(validRequest)))
                    .andExpect(status().isNotFound());
        }
    }

    // ── PATCH /api/v1/users/{id}/status ─────────────────────────────────────

    @Nested
    @DisplayName("PATCH /api/v1/users/{id}/status")
    class UpdateUserStatus {

        @Test
        @DisplayName("should return 200 and user with updated status")
        void success() throws Exception {
            UserResponse suspended = UserResponse.builder().id(1L).firstName("John").lastName("Doe")
                    .email("john.doe@example.com").username("johndoe")
                    .status(UserStatus.SUSPENDED).build();

            when(userService.updateUserStatus(1L, UserStatus.SUSPENDED)).thenReturn(suspended);

            mockMvc.perform(patch("/api/v1/users/1/status")
                            .header("X-User-Name", "admin")
                            .param("status", "SUSPENDED"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("SUSPENDED"));
        }
    }

    // ── DELETE /api/v1/users/{id} ────────────────────────────────────────────

    @Nested
    @DisplayName("DELETE /api/v1/users/{id}")
    class DeleteUser {

        @Test
        @DisplayName("should return 200 on successful deletion")
        void success() throws Exception {
            doNothing().when(userService).deleteUser(1L);

            mockMvc.perform(delete("/api/v1/users/1")
                            .header("X-User-Name", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("success"))
                    .andExpect(jsonPath("$.message").value("User deleted successfully"));
        }

        @Test
        @DisplayName("should return 404 when user not found")
        void notFound() throws Exception {
            doThrow(new UserNotFoundException(99L)).when(userService).deleteUser(99L);

            mockMvc.perform(delete("/api/v1/users/99")
                            .header("X-User-Name", "admin"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value("error"));
        }
    }

    // ── GET /api/v1/users/{id}/audit-logs ───────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/users/{id}/audit-logs")
    class GetUserAuditLogs {

        @Test
        @DisplayName("should return complete audit trail for a user")
        void success() throws Exception {
            AuditLogResponse log = AuditLogResponse.builder()
                    .id(1L).entityName("User").entityId(1L)
                    .action(AuditAction.CREATE).changedBy("admin")
                    .changedAt(LocalDateTime.now()).description("User account created: johndoe")
                    .build();

            when(userService.getUserAuditLogs(1L)).thenReturn(List.of(log));

            mockMvc.perform(get("/api/v1/users/1/audit-logs"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].action").value("CREATE"))
                    .andExpect(jsonPath("$.data[0].changedBy").value("admin"));
        }
    }

    // ── GET /api/v1/users/audit-logs ────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/users/audit-logs")
    class GetAllAuditLogs {

        @Test
        @DisplayName("should return all audit logs")
        void success() throws Exception {
            AuditLogResponse log = AuditLogResponse.builder()
                    .id(1L).entityName("User").entityId(1L)
                    .action(AuditAction.UPDATE).changedBy("hr-manager")
                    .changedAt(LocalDateTime.now()).description("Status changed from ACTIVE to INACTIVE")
                    .build();

            when(userService.getAllAuditLogs()).thenReturn(List.of(log));

            mockMvc.perform(get("/api/v1/users/audit-logs"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].action").value("UPDATE"));
        }
    }
}
