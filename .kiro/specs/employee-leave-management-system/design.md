# Design Document: Employee Leave Management System (ELMS)

## Overview

The Employee Leave Management System is a full-stack web application with a Spring Boot 4.0.6 / Java 25 REST API backend and an Angular frontend. The backend exposes a secured JSON API consumed by the Angular SPA. All state is persisted in MySQL via Spring Data JPA. Authentication is stateless, using JWT tokens signed with HMAC-SHA256. Authorization is enforced through Spring Security's method-level and URL-level role checks.

The system supports three roles — EMPLOYEE, MANAGER, and ADMIN — each with a distinct set of permitted operations. The core domain revolves around leave requests moving through a well-defined state machine (PENDING → APPROVED | REJECTED | CANCELLED) and a leave balance that is decremented only on approval and never goes negative.

### Key Design Decisions

- **Stateless JWT auth**: No server-side session state; every request carries a self-contained token. This simplifies horizontal scaling.
- **jjwt library**: The `io.jsonwebtoken:jjwt` library (0.12.x) is used for JWT generation and parsing. It is the most widely adopted Java JWT library, supports HMAC-SHA256 natively, and is compatible with Java 25.
- **Spring Security filter chain**: A custom `OncePerRequestFilter` validates the JWT before the request reaches any controller, keeping security concerns out of business logic.
- **Global exception handler**: A single `@ControllerAdvice` class translates all domain exceptions and validation failures into a consistent JSON error envelope, so clients never see raw Spring error pages.
- **Pagination via Spring Data**: All list endpoints use `Pageable` and return a uniform `PaginationResponse<T>` wrapper, ensuring consistent metadata across all list APIs.
- **Angular standalone components + Angular Material**: The frontend uses Angular 17+ standalone components with Angular Material for responsive, accessible UI components.

---

## Architecture

The system follows a layered architecture on the backend and a feature-module architecture on the frontend.

```mermaid
graph TD
    subgraph Angular Frontend
        A[Auth Module] --> G[HTTP Interceptor]
        B[Leave Module] --> G
        C[Dashboard Module] --> G
        G --> H[Auth Guard]
    end

    subgraph Spring Boot Backend
        I[JWT Filter] --> J[Spring Security]
        J --> K[Auth Controller]
        J --> L[Leave Controller]
        J --> M[User Controller]
        K --> N[Auth Service]
        L --> O[Leave Service]
        M --> P[User Service]
        N --> Q[JWT Service]
        N --> R[User Repository]
        O --> S[Leave Repository]
        O --> R
        P --> R
    end

    subgraph MySQL
        T[(users)]
        U[(leave_requests)]
    end

    G -->|HTTPS + Bearer JWT| I
    R --> T
    S --> U
```

### Request Flow

1. Angular sends an HTTP request with `Authorization: Bearer <token>` via the HTTP Interceptor.
2. The `JwtAuthFilter` extracts and validates the token. On success it populates the `SecurityContext`.
3. Spring Security checks URL-level role permissions.
4. The controller delegates to the service layer.
5. The service applies business rules and calls repositories.
6. The repository executes JPA queries against MySQL.
7. The response travels back through the same layers.

---

## Components and Interfaces

### Backend Components

#### `JwtService`

Responsible for JWT lifecycle management.

```java
public interface JwtService {
    String generateToken(UserDetails userDetails);
    String extractUsername(String token);
    String extractRole(String token);
    boolean isTokenValid(String token, UserDetails userDetails);
    boolean isTokenExpired(String token);
}
```


#### `AuthService`

Handles registration and login.

```java
public interface AuthService {
    AuthResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
}
```

#### `LeaveService`

Encapsulates all leave request business logic.

```java
public interface LeaveService {
    LeaveResponse applyLeave(LeaveRequest request, String employeeEmail);
    LeaveResponse cancelLeave(Long leaveId, String employeeEmail);
    LeaveResponse approveLeave(Long leaveId);
    LeaveResponse rejectLeave(Long leaveId, String rejectionReason);
    PaginationResponse<LeaveResponse> getMyLeaves(String employeeEmail, Pageable pageable);
    PaginationResponse<LeaveResponse> getPendingLeaves(Pageable pageable);
    AnalyticsResponse getAnalytics();
}
```

#### `UserService`

Manages user profiles and leave balances.

```java
public interface UserService {
    LeaveBalanceResponse getLeaveBalance(String employeeEmail);
    PaginationResponse<UserResponse> getAllEmployees(Pageable pageable);
}
```

#### `JwtAuthFilter`

A `OncePerRequestFilter` that:
1. Reads the `Authorization` header.
2. Extracts the Bearer token.
3. Validates the token via `JwtService`.
4. Populates `SecurityContextHolder` on success.
5. Returns HTTP 401 on any failure.

#### `GlobalExceptionHandler`

A `@ControllerAdvice` that maps exceptions to HTTP responses:

| Exception | HTTP Status |
|---|---|
| `UserNotFoundException` | 404 |
| `LeaveNotFoundException` | 404 |
| `InvalidLeaveRequestException` | 400 |
| `LeaveConflictException` | 409 |
| `InsufficientLeaveBalanceException` | 400 |
| `MethodArgumentNotValidException` | 400 (field map) |
| `AccessDeniedException` | 403 |
| `AuthenticationException` | 401 |
| `DuplicateEmailException` | 409 |

All responses use a common envelope:

```json
{
  "status": 400,
  "message": "Validation failed",
  "timestamp": "2025-08-01T10:00:00Z",
  "errors": { "email": "must be a valid email address" }
}
```

### REST API Endpoints

| Method | Path | Roles | Description |
|---|---|---|---|
| POST | `/api/auth/register` | Public | Register new user |
| POST | `/api/auth/login` | Public | Login and receive JWT |
| POST | `/api/leaves/apply` | EMPLOYEE | Apply for leave |
| GET | `/api/leaves/my-leaves` | EMPLOYEE | Paginated leave history |
| PUT | `/api/leaves/{id}/cancel` | EMPLOYEE | Cancel pending leave |
| GET | `/api/leaves/balance` | EMPLOYEE | Get leave balance |
| GET | `/api/leaves/pending` | MANAGER, ADMIN | View pending requests |
| PUT | `/api/leaves/{id}/approve` | MANAGER, ADMIN | Approve leave |
| PUT | `/api/leaves/{id}/reject` | MANAGER, ADMIN | Reject leave |
| GET | `/api/users/employees` | MANAGER, ADMIN | Paginated employee list |
| GET | `/api/leaves/analytics` | MANAGER, ADMIN | Leave analytics |

### Angular Frontend Components

| Component | Route | Guard | Description |
|---|---|---|---|
| `LoginComponent` | `/login` | None | Login form |
| `RegisterComponent` | `/register` | None | Registration form |
| `EmployeeDashboardComponent` | `/dashboard` | AuthGuard (EMPLOYEE) | Employee summary |
| `ManagerDashboardComponent` | `/manager/dashboard` | AuthGuard (MANAGER/ADMIN) | Manager summary |
| `ApplyLeaveComponent` | `/leaves/apply` | AuthGuard (EMPLOYEE) | Leave application form |
| `MyLeavesComponent` | `/leaves/my-leaves` | AuthGuard (EMPLOYEE) | Leave history table |
| `PendingLeavesComponent` | `/manager/pending` | AuthGuard (MANAGER/ADMIN) | Pending requests table |
| `EmployeeListComponent` | `/manager/employees` | AuthGuard (MANAGER/ADMIN) | Employee list table |


---

## Data Models

### Entity: `User`

```java
@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false, length = 100)
    private String department;

    @Column(nullable = false)
    private Integer leaveBalance; // initialized to 20
}
```

### Entity: `LeaveRequest`

```java
@Entity
@Table(name = "leave_requests")
public class LeaveRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User employee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LeaveType leaveType;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    private Integer durationDays; // always = endDate - startDate + 1

    @Column(nullable = false, length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LeaveStatus status; // PENDING on creation

    @Column(nullable = false)
    private LocalDate appliedDate;

    @Column(length = 500)
    private String rejectionReason; // populated only on REJECTED
}
```

### Enumerations

```java
public enum Role        { EMPLOYEE, MANAGER, ADMIN }
public enum LeaveStatus { PENDING, APPROVED, REJECTED, CANCELLED }
public enum LeaveType   { ANNUAL, SICK, CASUAL, MATERNITY, PATERNITY, UNPAID }
```

### DTOs

**`RegisterRequest`**
```json
{ "name": "string", "email": "string", "password": "string", "role": "EMPLOYEE|MANAGER|ADMIN", "department": "string" }
```

**`LoginRequest`**
```json
{ "email": "string", "password": "string" }
```

**`AuthResponse`**
```json
{ "token": "string", "name": "string", "email": "string", "role": "string" }
```

**`LeaveRequest` (DTO)**
```json
{ "leaveType": "ANNUAL|SICK|...", "startDate": "YYYY-MM-DD", "endDate": "YYYY-MM-DD", "reason": "string" }
```

**`LeaveResponse`**
```json
{ "id": 1, "leaveType": "ANNUAL", "startDate": "...", "endDate": "...", "durationDays": 3, "reason": "...", "status": "PENDING", "appliedDate": "...", "rejectionReason": null }
```

**`PaginationResponse<T>`**
```json
{ "content": [...], "totalElements": 50, "totalPages": 5, "currentPage": 0, "pageSize": 10 }
```

**`AnalyticsResponse`**
```json
{
  "byStatus": { "PENDING": 5, "APPROVED": 20, "REJECTED": 3, "CANCELLED": 2 },
  "byDepartment": { "Engineering": 15, "HR": 10 },
  "byLeaveType": { "ANNUAL": 12, "SICK": 8 }
}
```

### Leave State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING : Employee applies
    PENDING --> APPROVED : Manager/Admin approves (balance sufficient)
    PENDING --> REJECTED : Manager/Admin rejects (with reason)
    PENDING --> CANCELLED : Employee cancels
    APPROVED --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
```

Only the transitions shown above are valid. Any other transition attempt returns HTTP 400.

### MySQL Schema

```sql
CREATE TABLE users (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role          ENUM('EMPLOYEE','MANAGER','ADMIN') NOT NULL,
    department    VARCHAR(100) NOT NULL,
    leave_balance INT NOT NULL DEFAULT 20
);

CREATE TABLE leave_requests (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT NOT NULL,
    leave_type       ENUM('ANNUAL','SICK','CASUAL','MATERNITY','PATERNITY','UNPAID') NOT NULL,
    start_date       DATE NOT NULL,
    end_date         DATE NOT NULL,
    duration_days    INT NOT NULL,
    reason           VARCHAR(500) NOT NULL,
    status           ENUM('PENDING','APPROVED','REJECTED','CANCELLED') NOT NULL DEFAULT 'PENDING',
    applied_date     DATE NOT NULL,
    rejection_reason VARCHAR(500),
    CONSTRAINT fk_user FOREIGN KEY (user_id) REFERENCES users(id)
);
```


---

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system — essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

The ELMS backend contains substantial pure business logic (JWT claim encoding/decoding, leave duration calculation, balance arithmetic, state machine transitions, pagination invariants, and analytics aggregation) that is well-suited to property-based testing. The following properties are derived from the acceptance criteria prework analysis. Redundant properties have been consolidated.

**Property Reflection (Redundancy Elimination):**
- Requirements 6.1 and 6.4 both state the isolation invariant for leave history — consolidated into Property 6.
- Requirements 2.6 and 17.4 both state the JWT round-trip property — consolidated into Property 2.
- Requirements 6.5, 11.5, 12.4, 16.5, and 16.6 all state pagination completeness/uniqueness invariants — consolidated into Properties 9 and 10.
- Requirements 9.6 and 10.6 both state the state machine invariant for non-PENDING requests — consolidated with 7.5 into Property 7.

---

### Property 1: Password Hashing Round-Trip

*For any* valid registration input, the password stored in the database SHALL be a BCrypt hash such that `BCryptPasswordEncoder.matches(plaintext, storedHash)` returns `true`, and the stored hash SHALL NOT equal the plaintext password.

**Validates: Requirements 1.7**

---

### Property 2: JWT Claims Round-Trip

*For any* user with a given email and role, generating a JWT token and then parsing it SHALL yield the same email (as subject) and the same role (as custom claim) that were embedded at generation time.

**Validates: Requirements 2.5, 2.6, 17.2, 17.4**

---

### Property 3: JWT Token Uniqueness

*For any* two users with distinct emails, the JWT tokens generated for each user SHALL be distinct (no two different users share the same token).

**Validates: Requirements 2.7**

---

### Property 4: Registration–Login Round-Trip

*For any* valid registration payload (unique email, valid name, password ≥ 8 chars, valid role, non-blank department), registering the user and then immediately logging in with the same email and password SHALL succeed and return a non-null JWT token.

**Validates: Requirements 1.8**

---

### Property 5: Leave Duration Invariant

*For any* valid leave request where `startDate ≤ endDate`, the `durationDays` field stored in the `LeaveRequest` record SHALL equal `(endDate − startDate + 1)`.

**Validates: Requirements 5.7**

---

### Property 6: Leave Ownership and Isolation Invariant

*For any* employee who requests their own leave history, every `LeaveRequest` record in the response SHALL have a `userId` equal to the authenticated employee's ID, and no record belonging to a different employee SHALL appear.

**Validates: Requirements 5.8, 6.1, 6.4**

---

### Property 7: Leave State Machine Invariant

*For any* `LeaveRequest` whose current status is APPROVED, REJECTED, or CANCELLED, any attempt to transition it (via approve, reject, or cancel) SHALL return an error. The only valid transitions are: PENDING → APPROVED, PENDING → REJECTED, PENDING → CANCELLED.

**Validates: Requirements 7.5, 9.6, 10.6**

---

### Property 8: Leave Balance Arithmetic Invariant

*For any* employee and any sequence of valid leave operations (apply, approve, reject, cancel), the employee's `leaveBalance` SHALL always equal `20 − sum(durationDays of all APPROVED LeaveRequests for that employee)`, and SHALL never be negative.

**Validates: Requirements 8.2, 8.3, 9.5**

---

### Property 9: Balance Unchanged on Cancellation and Rejection

*For any* employee with a PENDING leave request, cancelling or rejecting that request SHALL leave the employee's `leaveBalance` unchanged.

**Validates: Requirements 7.6, 10.5**

---

### Property 10: Balance Deduction on Approval

*For any* employee with a PENDING leave request of duration D days and a current balance B ≥ D, approving that request SHALL result in a new balance of exactly `B − D`.

**Validates: Requirements 9.1, 9.5**

---

### Property 11: Pending List Status Filter Invariant

*For any* set of leave requests with mixed statuses, every record returned by the pending-leaves endpoint SHALL have status PENDING, and no record with status APPROVED, REJECTED, or CANCELLED SHALL appear.

**Validates: Requirements 11.1, 11.4**

---

### Property 12: Analytics Completeness Invariant

*For any* set of leave requests in the system, the sum of counts across all `LeaveStatus` groups in the analytics response SHALL equal the total number of `LeaveRequest` records, and the sum of counts across all `LeaveType` groups SHALL also equal the total number of `LeaveRequest` records.

**Validates: Requirements 13.4, 13.5**

---

### Property 13: Validation Completeness Invariant

*For any* request body with N invalid fields (N ≥ 1), the validation error response SHALL contain error details for all N invalid fields in a single HTTP 400 response — no invalid field is silently ignored.

**Validates: Requirements 15.7**

---

### Property 14: Pagination Page-Size Invariant

*For any* paginated query with requested page size S, the number of elements in any single page of results SHALL be less than or equal to S.

**Validates: Requirements 16.4**

---

### Property 15: Pagination Completeness and Uniqueness Invariant

*For any* paginated query, iterating through all pages and collecting all elements SHALL yield: (a) a total element count equal to the `totalElements` value reported in the metadata, and (b) no element appearing on more than one page.

**Validates: Requirements 6.5, 6.6, 11.5, 12.3, 12.4, 16.5, 16.6**

---

### Property 16: Password Hash Not Exposed in Responses

*For any* employee list response or user profile response, the JSON payload SHALL NOT contain a field named `password`, `passwordHash`, or any equivalent that exposes the stored credential.

**Validates: Requirements 12.5**

---

### Property 17: JWT Invalid Token Rejection Invariant

*For any* protected endpoint and any invalid JWT (expired, tampered signature, malformed, or absent), the system SHALL return HTTP 401 regardless of the endpoint path or HTTP method.

**Validates: Requirements 3.6**

---

### Property 18: Role Access Control Invariant

*For any* role-endpoint combination where the role does not have permission, the system SHALL return HTTP 403. No unauthorized role SHALL ever receive a successful response from a restricted endpoint.

**Validates: Requirements 4.6**


---

## Error Handling

### Backend Error Strategy

All exceptions are handled centrally by `GlobalExceptionHandler` (`@ControllerAdvice`). No controller or service method returns raw error strings — they throw typed exceptions that the handler translates.

**Custom Exception Hierarchy:**

```
RuntimeException
├── UserNotFoundException          → 404
├── LeaveNotFoundException         → 404
├── DuplicateEmailException        → 409
├── LeaveConflictException         → 409
├── InvalidLeaveRequestException   → 400
│   ├── PastDateException
│   ├── InvalidDateRangeException
│   └── InvalidLeaveStateException
└── InsufficientLeaveBalanceException → 400
```

**Error Response Envelope:**

```java
public record ErrorResponse(
    int status,
    String message,
    Instant timestamp,
    Map<String, String> errors  // null for non-validation errors
) {}
```

**Rules:**
- Stack traces, class names, and internal details are never included in responses.
- Validation errors (`MethodArgumentNotValidException`) return a map of `fieldName → errorMessage` so the frontend can display inline errors.
- Spring Security exceptions (`AccessDeniedException`, `AuthenticationException`) are handled via `AuthenticationEntryPoint` and `AccessDeniedHandler` beans to ensure consistent JSON format (not Spring's default HTML error page).

### Frontend Error Strategy

- The Angular `HTTP_Interceptor` catches HTTP 401 responses globally, clears the stored JWT, and redirects to `/login`.
- HTTP 403 responses are caught per-component and display a "You do not have permission" message.
- HTTP 400 responses with a field-error map are parsed and displayed as inline form validation messages.
- HTTP 500 and network errors display a generic "Something went wrong. Please try again." toast notification with a retry button.
- All API calls use RxJS `catchError` to prevent unhandled promise rejections.

---

## Testing Strategy

### Dual Testing Approach

The testing strategy combines unit/example-based tests for specific scenarios with property-based tests for universal invariants.

### Property-Based Testing

**Library:** `net.jqwik:jqwik` (version 1.9.x) — the standard property-based testing library for Java, compatible with JUnit 5 and Java 25. It integrates with Spring Boot's test slice annotations.

**Configuration:** Each `@Property` test runs a minimum of **100 tries** (configured via `@Property(tries = 100)`).

**Tag format:** Each property test is annotated with a comment referencing the design property:
```
// Feature: employee-leave-management-system, Property N: <property_text>
```

**Properties to implement as `@Property` tests:**

| Property | Test Class | What Varies |
|---|---|---|
| 1 — Password Hashing Round-Trip | `PasswordHashingPropertyTest` | Random plaintext passwords (length ≥ 8) |
| 2 — JWT Claims Round-Trip | `JwtServicePropertyTest` | Random email strings and Role enum values |
| 3 — JWT Token Uniqueness | `JwtServicePropertyTest` | Pairs of distinct user emails |
| 4 — Registration–Login Round-Trip | `AuthServicePropertyTest` | Random valid registration payloads |
| 5 — Leave Duration Invariant | `LeaveServicePropertyTest` | Random valid date pairs (start ≤ end) |
| 6 — Leave Ownership Invariant | `LeaveServicePropertyTest` | Random employees and leave requests |
| 7 — State Machine Invariant | `LeaveServicePropertyTest` | Random non-PENDING leave states |
| 8 — Balance Arithmetic Invariant | `LeaveBalancePropertyTest` | Random sequences of leave operations |
| 9 — Balance Unchanged on Cancel/Reject | `LeaveBalancePropertyTest` | Random PENDING requests |
| 10 — Balance Deduction on Approval | `LeaveBalancePropertyTest` | Random valid approval scenarios |
| 11 — Pending List Status Filter | `LeaveServicePropertyTest` | Random mixed-status leave sets |
| 12 — Analytics Completeness | `AnalyticsPropertyTest` | Random leave request datasets |
| 13 — Validation Completeness | `ValidationPropertyTest` | Random multi-field invalid request bodies |
| 14 — Pagination Page-Size Invariant | `PaginationPropertyTest` | Random page sizes and dataset sizes |
| 15 — Pagination Completeness/Uniqueness | `PaginationPropertyTest` | Random datasets and page configurations |
| 16 — Password Not Exposed | `UserServicePropertyTest` | Random employee datasets |
| 17 — JWT Invalid Token Rejection | `JwtFilterPropertyTest` | Random invalid token strings |
| 18 — Role Access Control Invariant | `RbacPropertyTest` | All role-endpoint combinations |

### Unit / Example-Based Tests

Unit tests use JUnit 5 + Mockito and cover:
- Specific happy-path scenarios (valid registration, valid login, valid leave apply/approve/reject/cancel).
- Specific error scenarios (duplicate email, wrong password, past date, overlapping leave, insufficient balance, non-existent resource).
- Edge cases (empty leave history, page beyond last page, zero balance approval attempt).
- `GlobalExceptionHandler` response format for each exception type.
- Angular component tests using Jasmine/Karma for form validation, route guard behavior, and HTTP interceptor logic.

### Integration Tests

Integration tests use `@SpringBootTest` with an in-memory H2 database (or Testcontainers MySQL) and cover:
- Full registration → login → apply → approve flow.
- JWT filter correctly blocking unauthenticated requests.
- Role-based endpoint access (EMPLOYEE cannot reach manager endpoints).
- Pagination metadata accuracy against real data.

### Frontend Tests

- **Unit tests**: Jasmine/Karma for Angular services, guards, and interceptors.
- **Component tests**: Angular Testing Library for form submission, error display, and loading states.
- **E2E tests** (optional): Cypress for critical user journeys (register → login → apply leave → view history).

