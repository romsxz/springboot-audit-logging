package com.example.auditlogging.service;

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
import com.example.auditlogging.service.impl.UserServiceImpl;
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
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService – Unit Tests")
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogRepository auditLogRepository;

    /**
     * Use a real (spy) ObjectMapper so toJson() works correctly without
     * having to stub every writeValueAsString() call.
     */
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @InjectMocks
    private UserServiceImpl userService;

    private User      testUser;
    private UserRequest testRequest;

    @BeforeEach
    void setUp() {
        AuditContextHolder.setCurrentAuditor("test-admin");

        testUser = User.builder()
                .id(1L)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .username("johndoe")
                .department("Engineering")
                .status(UserStatus.ACTIVE)
                .build();

        testRequest = UserRequest.builder()
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .username("johndoe")
                .department("Engineering")
                .build();
    }

    // ── CREATE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("createUser()")
    class CreateUser {

        @Test
        @DisplayName("should create user and save one audit log with CREATE action")
        void success() {
            when(userRepository.existsByEmail(anyString())).thenReturn(false);
            when(userRepository.existsByUsername(anyString())).thenReturn(false);
            when(userRepository.save(any(User.class))).thenReturn(testUser);
            when(auditLogRepository.save(any(AuditLog.class))).thenReturn(new AuditLog());

            UserResponse response = userService.createUser(testRequest);

            assertThat(response).isNotNull();
            assertThat(response.getFirstName()).isEqualTo("John");
            assertThat(response.getEmail()).isEqualTo("john.doe@example.com");
            assertThat(response.getStatus()).isEqualTo(UserStatus.ACTIVE);

            verify(userRepository).save(any(User.class));
            verify(auditLogRepository).save(argThat(log ->
                    log.getAction()     == AuditAction.CREATE &&
                    log.getEntityName().equals("User") &&
                    log.getChangedBy().equals("test-admin") &&
                    log.getOldValue()   == null
            ));
        }

        @Test
        @DisplayName("should throw DuplicateResourceException when email already exists")
        void duplicateEmail() {
            when(userRepository.existsByEmail(anyString())).thenReturn(true);

            assertThatThrownBy(() -> userService.createUser(testRequest))
                    .isInstanceOf(DuplicateResourceException.class)
                    .hasMessageContaining("Email already in use");

            verify(userRepository, never()).save(any());
            verify(auditLogRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw DuplicateResourceException when username already taken")
        void duplicateUsername() {
            when(userRepository.existsByEmail(anyString())).thenReturn(false);
            when(userRepository.existsByUsername(anyString())).thenReturn(true);

            assertThatThrownBy(() -> userService.createUser(testRequest))
                    .isInstanceOf(DuplicateResourceException.class)
                    .hasMessageContaining("Username already taken");

            verify(userRepository, never()).save(any());
        }
    }

    // ── READ ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getUserById()")
    class GetUserById {

        @Test
        @DisplayName("should return user when found")
        void success() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));

            UserResponse response = userService.getUserById(1L);

            assertThat(response.getId()).isEqualTo(1L);
            assertThat(response.getUsername()).isEqualTo("johndoe");
        }

        @Test
        @DisplayName("should throw UserNotFoundException when user does not exist")
        void notFound() {
            when(userRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.getUserById(99L))
                    .isInstanceOf(UserNotFoundException.class)
                    .hasMessageContaining("User not found with id: 99");
        }
    }

    @Nested
    @DisplayName("getAllUsers()")
    class GetAllUsers {

        @Test
        @DisplayName("should return all users")
        void success() {
            User user2 = User.builder().id(2L).firstName("Jane").lastName("Smith")
                    .email("jane@example.com").username("janesmith").status(UserStatus.ACTIVE).build();

            when(userRepository.findAll()).thenReturn(Arrays.asList(testUser, user2));

            List<UserResponse> list = userService.getAllUsers();

            assertThat(list).hasSize(2);
            assertThat(list.get(0).getUsername()).isEqualTo("johndoe");
            assertThat(list.get(1).getUsername()).isEqualTo("janesmith");
        }
    }

    @Nested
    @DisplayName("getUsersByStatus()")
    class GetUsersByStatus {

        @Test
        @DisplayName("should filter by status")
        void success() {
            when(userRepository.findByStatus(UserStatus.ACTIVE)).thenReturn(List.of(testUser));

            List<UserResponse> list = userService.getUsersByStatus(UserStatus.ACTIVE);

            assertThat(list).hasSize(1);
            assertThat(list.get(0).getStatus()).isEqualTo(UserStatus.ACTIVE);
        }
    }

    // ── UPDATE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("updateUser()")
    class UpdateUser {

        @Test
        @DisplayName("should update fields and record UPDATE audit log with old and new values")
        void success() {
            // Use the same email/username → duplicate checks are short-circuited (no stubs needed)
            UserRequest updateReq = UserRequest.builder()
                    .firstName("Johnny").lastName("Doe")
                    .email("john.doe@example.com").username("johndoe")
                    .department("Platform Engineering").build();

            User saved = User.builder().id(1L).firstName("Johnny").lastName("Doe")
                    .email("john.doe@example.com").username("johndoe")
                    .department("Platform Engineering").status(UserStatus.ACTIVE).build();

            when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
            when(userRepository.save(any(User.class))).thenReturn(saved);
            when(auditLogRepository.save(any(AuditLog.class))).thenReturn(new AuditLog());

            UserResponse response = userService.updateUser(1L, updateReq);

            assertThat(response.getFirstName()).isEqualTo("Johnny");
            assertThat(response.getDepartment()).isEqualTo("Platform Engineering");

            verify(auditLogRepository).save(argThat(log ->
                    log.getAction()   == AuditAction.UPDATE &&
                    log.getEntityId().equals(1L) &&
                    log.getOldValue() != null &&
                    log.getNewValue() != null
            ));
        }

        @Test
        @DisplayName("should throw UserNotFoundException when user does not exist")
        void notFound() {
            when(userRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.updateUser(99L, testRequest))
                    .isInstanceOf(UserNotFoundException.class);

            verify(auditLogRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw DuplicateResourceException when switching to already-used email")
        void duplicateEmailOnUpdate() {
            UserRequest updateReq = UserRequest.builder()
                    .firstName("John").lastName("Doe")
                    .email("other@example.com").username("johndoe")
                    .department("Engineering").build();

            when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
            when(userRepository.existsByEmail("other@example.com")).thenReturn(true);

            assertThatThrownBy(() -> userService.updateUser(1L, updateReq))
                    .isInstanceOf(DuplicateResourceException.class);
        }
    }

    @Nested
    @DisplayName("updateUserStatus()")
    class UpdateUserStatus {

        @Test
        @DisplayName("should change status and record audit log")
        void success() {
            User suspended = User.builder().id(1L).firstName("John").lastName("Doe")
                    .email("john.doe@example.com").username("johndoe")
                    .status(UserStatus.SUSPENDED).build();

            when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
            when(userRepository.save(any(User.class))).thenReturn(suspended);
            when(auditLogRepository.save(any(AuditLog.class))).thenReturn(new AuditLog());

            UserResponse response = userService.updateUserStatus(1L, UserStatus.SUSPENDED);

            assertThat(response.getStatus()).isEqualTo(UserStatus.SUSPENDED);
            verify(auditLogRepository).save(argThat(log ->
                    log.getAction() == AuditAction.UPDATE &&
                    log.getDescription().contains("SUSPENDED")
            ));
        }
    }

    // ── DELETE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("deleteUser()")
    class DeleteUser {

        @Test
        @DisplayName("should delete user and record DELETE audit log with old snapshot")
        void success() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
            doNothing().when(userRepository).delete(any(User.class));
            when(auditLogRepository.save(any(AuditLog.class))).thenReturn(new AuditLog());

            assertThatCode(() -> userService.deleteUser(1L)).doesNotThrowAnyException();

            verify(userRepository).delete(testUser);
            verify(auditLogRepository).save(argThat(log ->
                    log.getAction()   == AuditAction.DELETE &&
                    log.getEntityId().equals(1L) &&
                    log.getOldValue() != null &&
                    log.getNewValue() == null
            ));
        }

        @Test
        @DisplayName("should throw UserNotFoundException when user does not exist")
        void notFound() {
            when(userRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.deleteUser(99L))
                    .isInstanceOf(UserNotFoundException.class);

            verify(userRepository, never()).delete(any());
            verify(auditLogRepository, never()).save(any());
        }
    }

    // ── AUDIT LOGS ───────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getUserAuditLogs()")
    class GetUserAuditLogs {

        @Test
        @DisplayName("should return logs ordered newest first")
        void success() {
            AuditLog create = AuditLog.builder().id(1L).entityName("User").entityId(1L)
                    .action(AuditAction.CREATE).changedBy("admin")
                    .changedAt(LocalDateTime.now().minusDays(1)).description("created").build();
            AuditLog update = AuditLog.builder().id(2L).entityName("User").entityId(1L)
                    .action(AuditAction.UPDATE).changedBy("admin")
                    .changedAt(LocalDateTime.now()).description("updated").build();

            when(auditLogRepository.findByEntityIdAndEntityNameOrderByChangedAtDesc(1L, "User"))
                    .thenReturn(Arrays.asList(update, create));

            List<AuditLogResponse> logs = userService.getUserAuditLogs(1L);

            assertThat(logs).hasSize(2);
            assertThat(logs.get(0).getAction()).isEqualTo(AuditAction.UPDATE);
            assertThat(logs.get(1).getAction()).isEqualTo(AuditAction.CREATE);
        }
    }

    @Nested
    @DisplayName("getAllAuditLogs()")
    class GetAllAuditLogs {

        @Test
        @DisplayName("should return all audit logs across all entities")
        void success() {
            AuditLog log = AuditLog.builder().id(1L).entityName("User").entityId(1L)
                    .action(AuditAction.CREATE).changedBy("admin")
                    .changedAt(LocalDateTime.now()).description("created").build();

            when(auditLogRepository.findAllByOrderByChangedAtDesc()).thenReturn(List.of(log));

            List<AuditLogResponse> logs = userService.getAllAuditLogs();

            assertThat(logs).hasSize(1);
            assertThat(logs.get(0).getEntityName()).isEqualTo("User");
        }
    }
}
