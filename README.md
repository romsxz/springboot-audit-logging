# Spring Boot Audit Logging

A production-ready demonstration of **industry-standard audit logging** using Spring Boot 3.4, Spring Data JPA auditing, and a dedicated audit trail table — tracking *who* changed *what* and *when* across every user operation.

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [How Audit Logging Works](#how-audit-logging-works)
4. [Database Schema](#database-schema)
5. [API Endpoints](#api-endpoints)
6. [API Workflow](#api-workflow)
7. [Getting Started](#getting-started)
8. [Swagger UI](#swagger-ui)
9. [H2 Console](#h2-console)
10. [Running Tests](#running-tests)
11. [Advantages & Industry Best Practices Applied](#advantages--industry-best-practices-applied)
12. [Scaling to Production](#scaling-to-production)

---

## Technology Stack

| Technology | Version | Purpose |
|---|---|---|
| Spring Boot | 3.4.0 | Framework |
| Java | 17 | Language |
| Maven | 3.x | Build tool |
| Spring Data JPA / Hibernate | (managed) | ORM + auditing |
| H2 | (managed) | In-memory database |
| Lombok | (managed) | Boilerplate reduction |
| SpringDoc OpenAPI | 2.7.0 | Swagger UI |
| JUnit 5 + Mockito | (managed) | Unit testing |

---

## Project Structure

```
springboot-audit-logging/
├── src/
│   ├── main/
│   │   ├── java/com/example/auditlogging/
│   │   │   ├── AuditLoggingApplication.java      # @SpringBootApplication + @EnableJpaAuditing
│   │   │   ├── config/
│   │   │   │   ├── AuditContextHolder.java        # ThreadLocal storing the current actor
│   │   │   │   ├── AuditAwareImpl.java            # AuditorAware → feeds @CreatedBy / @LastModifiedBy
│   │   │   │   ├── AuditContextFilter.java        # Servlet filter: X-User-Name header → ThreadLocal
│   │   │   │   ├── OpenApiConfig.java             # Swagger UI configuration
│   │   │   │   └── DataInitializer.java           # Sample data on startup
│   │   │   ├── controller/
│   │   │   │   └── UserController.java            # REST endpoints
│   │   │   ├── dto/
│   │   │   │   ├── UserRequest.java               # Input DTO with validation
│   │   │   │   ├── UserResponse.java              # Output DTO (includes audit fields)
│   │   │   │   ├── AuditLogResponse.java          # Audit log output DTO
│   │   │   │   └── ApiResponse.java               # Standard response envelope
│   │   │   ├── entity/
│   │   │   │   ├── BaseAuditEntity.java           # @MappedSuperclass with audit columns
│   │   │   │   ├── User.java                      # Business entity (extends BaseAuditEntity)
│   │   │   │   └── AuditLog.java                  # Dedicated audit trail table
│   │   │   ├── enums/
│   │   │   │   ├── AuditAction.java               # CREATE | UPDATE | DELETE
│   │   │   │   └── UserStatus.java                # ACTIVE | INACTIVE | SUSPENDED | DELETED
│   │   │   ├── exception/
│   │   │   │   ├── UserNotFoundException.java
│   │   │   │   ├── DuplicateResourceException.java
│   │   │   │   └── GlobalExceptionHandler.java    # @RestControllerAdvice
│   │   │   ├── repository/
│   │   │   │   ├── UserRepository.java
│   │   │   │   └── AuditLogRepository.java
│   │   │   └── service/
│   │   │       ├── UserService.java               # Interface
│   │   │       └── impl/UserServiceImpl.java      # Dual-layer audit implementation
│   │   └── resources/
│   │       └── application.properties
│   └── test/java/com/example/auditlogging/
│       ├── AuditLoggingApplicationTests.java      # Context smoke test
│       ├── service/UserServiceTest.java           # Mockito service unit tests
│       └── controller/UserControllerTest.java     # Mockito + MockMvc controller tests
├── .gitignore
├── pom.xml
└── README.md
```

---

## How Audit Logging Works

This project implements a **dual-layer audit strategy**:

### Layer 1 — JPA Entity Auditing (`BaseAuditEntity`)

Spring Data JPA automatically populates four columns on every `INSERT` or `UPDATE`:

```
created_at   → @CreatedDate      (set once on INSERT, never updated)
updated_at   → @LastModifiedDate (updated on every save)
created_by   → @CreatedBy        (the principal who first created the record)
updated_by   → @LastModifiedBy   (the principal who last modified the record)
```

**How the actor is resolved:**

```
HTTP Request
  │  X-User-Name: alice
  ▼
AuditContextFilter              ← reads X-User-Name header
  │  AuditContextHolder.set("alice")   ← stores in ThreadLocal
  ▼
Spring Data JPA triggers save
  │
  ▼
AuditAwareImpl.getCurrentAuditor()   ← reads from ThreadLocal
  │  returns "alice"
  ▼
BaseAuditEntity.createdBy / updatedBy = "alice"
```

### Layer 2 — Explicit `AuditLog` Table

Before and after every mutating operation, `UserServiceImpl` captures the entity state as a **JSON snapshot** and writes a dedicated `audit_logs` row containing:

| Column | Description |
|---|---|
| `entity_name` | Domain object type (e.g., `"User"`) |
| `entity_id` | Primary key of the changed record |
| `action` | `CREATE` / `UPDATE` / `DELETE` |
| `changed_by` | Who performed the action |
| `changed_at` | Exact timestamp |
| `old_value` | Full JSON of the entity **before** the change (`null` for CREATE) |
| `new_value` | Full JSON of the entity **after** the change (`null` for DELETE) |
| `description` | Human-readable summary |

**Service-layer flow for an UPDATE:**

```
1. Load existing User → capture old_value = toJson(user)
2. Apply field changes
3. userRepository.save(user)          ← Layer 1: updatedAt / updatedBy auto-set
4. auditLogRepository.save(auditLog)  ← Layer 2: before/after diff persisted
```

---

## Database Schema

### `users` table

```sql
CREATE TABLE users (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    first_name  VARCHAR(100) NOT NULL,
    last_name   VARCHAR(100) NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    username    VARCHAR(50)  NOT NULL UNIQUE,
    department  VARCHAR(100),
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',

    -- Audit columns (auto-populated by Spring Data JPA)
    created_at  TIMESTAMP NOT NULL,
    updated_at  TIMESTAMP,
    created_by  VARCHAR(100) NOT NULL,
    updated_by  VARCHAR(100)
);
```

### `audit_logs` table

```sql
CREATE TABLE audit_logs (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    entity_name  VARCHAR(100) NOT NULL,
    entity_id    BIGINT       NOT NULL,
    action       VARCHAR(20)  NOT NULL,   -- CREATE | UPDATE | DELETE
    changed_by   VARCHAR(100) NOT NULL,
    changed_at   TIMESTAMP    NOT NULL,
    old_value    TEXT,                    -- JSON snapshot before change
    new_value    TEXT,                    -- JSON snapshot after change
    description  VARCHAR(500)
);
```

---

## API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/v1/users` | Create a new user |
| `GET` | `/api/v1/users` | List all users (with audit fields) |
| `GET` | `/api/v1/users/{id}` | Get user by ID |
| `GET` | `/api/v1/users/status/{status}` | Filter users by status |
| `PUT` | `/api/v1/users/{id}` | Full update of a user |
| `PATCH` | `/api/v1/users/{id}/status` | Change user account status |
| `DELETE` | `/api/v1/users/{id}` | Delete user (audit log preserved) |
| `GET` | `/api/v1/users/{id}/audit-logs` | Get audit trail for a specific user |
| `GET` | `/api/v1/users/audit-logs` | Get all audit logs (newest first) |

All responses use a standard envelope:

```json
{
  "status": "success",
  "message": "User created successfully",
  "timestamp": "2026-04-03T10:00:00",
  "data": { ... }
}
```

---

## API Workflow

### 1. Create a User

```bash
curl -X POST http://localhost:8080/api/v1/users \
  -H "Content-Type: application/json" \
  -H "X-User-Name: alice" \
  -d '{
    "firstName": "John",
    "lastName": "Doe",
    "email": "john.doe@example.com",
    "username": "johndoe",
    "department": "Engineering"
  }'
```

**What happens:**
- User is saved with `created_by = "alice"`, `created_at = <now>`
- An `audit_logs` row is written: `action=CREATE`, `old_value=null`, `new_value=<JSON>`

**Response:**

```json
{
  "status": "success",
  "message": "User created successfully",
  "data": {
    "id": 1,
    "firstName": "John",
    "email": "john.doe@example.com",
    "status": "ACTIVE",
    "createdAt": "2026-04-03T10:00:00",
    "createdBy": "alice"
  }
}
```

---

### 2. Update a User

```bash
curl -X PUT http://localhost:8080/api/v1/users/1 \
  -H "Content-Type: application/json" \
  -H "X-User-Name: bob" \
  -d '{
    "firstName": "Jonathan",
    "lastName": "Doe",
    "email": "john.doe@example.com",
    "username": "johndoe",
    "department": "Platform Engineering"
  }'
```

**What happens:**
- `updated_by = "bob"`, `updated_at = <now>` auto-populated
- Audit log records old JSON (firstName=John, department=Engineering) vs new JSON

---

### 3. Change User Status

```bash
curl -X PATCH "http://localhost:8080/api/v1/users/1/status?status=SUSPENDED" \
  -H "X-User-Name: hr-manager"
```

**Audit log description:** `"Status changed from ACTIVE to SUSPENDED for user: johndoe"`

---

### 4. View the Audit Trail for a User

```bash
curl http://localhost:8080/api/v1/users/1/audit-logs
```

**Response (most recent first):**

```json
{
  "data": [
    {
      "id": 3,
      "entityName": "User",
      "entityId": 1,
      "action": "UPDATE",
      "changedBy": "hr-manager",
      "changedAt": "2026-04-03T10:05:00",
      "oldValue": "{\"status\":\"ACTIVE\",...}",
      "newValue": "{\"status\":\"SUSPENDED\",...}",
      "description": "Status changed from ACTIVE to SUSPENDED for user: johndoe"
    },
    {
      "id": 2,
      "action": "UPDATE",
      "changedBy": "bob",
      "description": "User profile updated: johndoe"
    },
    {
      "id": 1,
      "action": "CREATE",
      "changedBy": "alice",
      "description": "User account created: johndoe"
    }
  ]
}
```

---

### 5. Delete a User

```bash
curl -X DELETE http://localhost:8080/api/v1/users/1 \
  -H "X-User-Name: super-admin"
```

**What happens:**
- User row is removed from `users` table
- Final `audit_logs` entry preserved with `action=DELETE`, `old_value=<last JSON snapshot>`, `new_value=null`
- The complete audit history in `audit_logs` **is retained** (crucial for compliance)

---

## Getting Started

### Prerequisites

- Java 17+
- Maven 3.6+

### Run the Application

```bash
# Clone / navigate to project
cd springboot-audit-logging

# Build and run
mvn spring-boot:run
```

The application starts on **http://localhost:8080**.

On startup, `DataInitializer` seeds three demo users so you can explore the API immediately.

---

## Swagger UI

Open **http://localhost:8080/swagger-ui.html** in your browser.

**Tips for using Swagger UI:**
1. Click **Authorize** (top right) — not required here, but the `X-User-Name` field is shown globally on every operation.
2. For write operations, fill in the `X-User-Name` header with a username (e.g., `admin`) to see it recorded in audit fields.
3. Use **Try it out** → **Execute** to call any endpoint.
4. The raw OpenAPI spec is at **http://localhost:8080/api-docs**.

---

## H2 Console

Browse the live database at **http://localhost:8080/h2-console**:

| Setting | Value |
|---------|-------|
| JDBC URL | `jdbc:h2:mem:auditdb` |
| Username | `sa` |
| Password | *(empty)* |

Useful queries:

```sql
-- View all users with audit columns
SELECT id, username, email, status, created_by, created_at, updated_by, updated_at
FROM users;

-- View the full audit trail
SELECT * FROM audit_logs ORDER BY changed_at DESC;

-- See who changed what and when
SELECT al.action, al.changed_by, al.changed_at, al.description, u.username
FROM audit_logs al
LEFT JOIN users u ON al.entity_id = u.id
ORDER BY al.changed_at DESC;
```

---

## Running Tests

```bash
# Run all tests
mvn test

# Run with verbose output
mvn test -Dsurefire.useFile=false
```

### Test Coverage

| Test Class | Tests | What's tested |
|---|---|---|
| `UserServiceTest` | 15 | Business logic, audit log creation, exception cases |
| `UserControllerTest` | 14 | HTTP status codes, JSON responses, validation, error handling |
| `AuditLoggingApplicationTests` | 1 | Spring context loads |

**Total: 30 tests**

All tests use `@ExtendWith(MockitoExtension.class)` — no Spring context overhead in unit tests.

---

## Advantages & Industry Best Practices Applied

### 1. Dual-Layer Audit Strategy

Most systems only implement one layer. This project combines:
- **JPA Entity Auditing** (automatic, zero boilerplate on the entity)
- **Explicit audit log table** (captures before/after JSON diffs, survives record deletion)

This is the pattern used in financial, healthcare, and government systems where full traceability is required.

### 2. ThreadLocal-Based Auditor Resolution

`AuditContextHolder` uses a `ThreadLocal` to propagate the current actor safely in a multi-threaded servlet container. The `finally` block in `AuditContextFilter` ensures no thread leaks between requests — a common source of hard-to-debug bugs in production.

### 3. Append-Only Audit Log

The `audit_logs` table is designed as **append-only**: no service method updates or deletes from it. Even when a `User` is deleted, their audit history is preserved. This is required by GDPR right-to-erasure exemptions for legal/financial records and SOX compliance.

### 4. Full Before/After JSON Diff

Each `AuditLog` row stores the **complete entity snapshot** as JSON before and after every change — not just individual field deltas. This enables:
- Point-in-time reconstruction of any record's state
- Compliance reporting without additional tooling
- Debugging "what was the value at time T?"

### 5. Standard Response Envelope

`ApiResponse<T>` wraps every response with `status`, `message`, `data`, and `timestamp`. This is the industry norm for REST APIs, making client-side error handling consistent and predictable.

### 6. Separation of Concerns

| Layer | Responsibility |
|---|---|
| `AuditContextFilter` | Resolves **who** (from HTTP header / later from SecurityContext) |
| `AuditContextHolder` | Stores the actor per-thread |
| `AuditAwareImpl` | Feeds the actor to Spring Data JPA |
| `BaseAuditEntity` | Declares the audit columns |
| `UserServiceImpl` | Orchestrates business logic + Layer 2 audit write |

Each layer has a single responsibility and can be replaced independently.

### 7. DTO Pattern — No Entity Leakage

Entities are never returned directly from controllers. `UserResponse` exposes only what clients need, and `UserRequest` validates input independently of the domain model.

### 8. Validated Input

All create/update requests use `@NotBlank`, `@Email`, `@Size` constraints enforced by Hibernate Validator before the service layer is ever called.

### 9. Indexed Audit Table

`audit_logs` has indexes on `(entity_name, entity_id)`, `changed_at`, `changed_by`, and `action`, matching the most common query patterns and keeping audit log retrieval fast even with millions of rows.

### 10. Clean Test Strategy

- Pure **Mockito unit tests** (no Spring context) for speed and isolation
- `@Spy ObjectMapper` (real object) so JSON serialisation is actually tested
- `MockMvc standaloneSetup` for controller tests — faster than `@WebMvcTest`
- Nested test classes grouped by method name for readability

---

## Scaling to Production

### Replace H2 with PostgreSQL or MySQL

```properties
# application-prod.properties
spring.datasource.url=jdbc:postgresql://db-host:5432/auditdb
spring.datasource.username=${DB_USER}
spring.datasource.password=${DB_PASS}
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
spring.jpa.hibernate.ddl-auto=validate   # Use Flyway/Liquibase instead
```

### Add Schema Migrations (Flyway / Liquibase)

Never use `ddl-auto=create-drop` in production. Use a migration tool:

```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>
```

### Integrate Spring Security

Replace the `X-User-Name` header with the authenticated principal:

```java
// AuditAwareImpl.java – production version
@Override
public Optional<String> getCurrentAuditor() {
    return Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
            .filter(Authentication::isAuthenticated)
            .map(Authentication::getName);
}
```

The `AuditContextFilter` is then no longer needed for actor resolution.

### Partition the Audit Log Table

For high-volume systems, partition `audit_logs` by `changed_at` (e.g., monthly):

```sql
-- PostgreSQL range partitioning
CREATE TABLE audit_logs (...)
PARTITION BY RANGE (changed_at);

CREATE TABLE audit_logs_2026_q1 PARTITION OF audit_logs
    FOR VALUES FROM ('2026-01-01') TO ('2026-04-01');
```

### Archive Old Audit Logs

Move records older than the retention window (e.g., 7 years for SOX) to cold storage (S3, Glacier) via a scheduled job:

```java
@Scheduled(cron = "0 0 2 1 * *")   // 2 AM on the 1st of every month
public void archiveOldAuditLogs() {
    LocalDateTime cutoff = LocalDateTime.now().minusYears(7);
    // export to S3 then delete from DB
}
```

### Stream Audit Events (Event-Driven Architecture)

For microservices, publish audit events to Kafka or RabbitMQ instead of writing synchronously:

```java
// After save
kafkaTemplate.send("audit-events", AuditEvent.of(user, AuditAction.UPDATE, actor));
```

A dedicated Audit Service consumes and persists these events independently.

### Async Audit Log Writing

For latency-sensitive APIs, write audit logs asynchronously:

```java
@Async("auditExecutor")
public void saveAuditLogAsync(AuditLog log) {
    auditLogRepository.save(log);
}
```

Configure a dedicated thread pool with a bounded queue and a dead-letter mechanism.

### Immutability Enforcement

In production, add a database trigger or row-level security policy to prevent any `UPDATE` or `DELETE` on `audit_logs`:

```sql
-- PostgreSQL
CREATE RULE no_update_audit AS ON UPDATE TO audit_logs DO INSTEAD NOTHING;
CREATE RULE no_delete_audit AS ON DELETE TO audit_logs DO INSTEAD NOTHING;
```

### Observability

Add metrics and tracing:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-tracing-bridge-otel</artifactId>
</dependency>
```

Expose the `traceId` in audit log entries so you can correlate audit events with distributed traces in Jaeger or Zipkin.
