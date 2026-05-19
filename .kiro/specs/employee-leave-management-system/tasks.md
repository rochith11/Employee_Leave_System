# Implementation Plan: Employee Leave Management System (ELMS)

## Overview

Implement the ELMS full-stack application incrementally: start with the Spring Boot project foundation (entities, enums, DTOs, repositories, exception hierarchy), then build the security layer (JWT + Spring Security), then the business services, then the REST controllers, and finally the Angular frontend. Property-based tests are placed immediately after the components they validate to catch regressions early.

---

## Tasks

- [ ] 1. Configure project dependencies and application properties
  - Add `io.jsonwebtoken:jjwt-api`, `jjwt-impl`, `jjwt-jackson` (0.12.x) to `pom.xml`
  - Add `net.jqwik:jqwik` (1.9.x) and `com.h2database:h2` (test scope) to `pom.xml`
  - Configure `application.properties`: datasource (MySQL), JPA DDL auto, JWT secret key, JWT expiration (86400000 ms)
  - _Requirements: 2.5, 17.1_

- [ ] 2. Define domain enumerations, entities, and MySQL schema
  - [ ] 2.1 Create `Role`, `LeaveStatus`, and `LeaveType` enumerations in `com.example.employee_leave_system.model`
    - _Requirements: 1.6, 5.5_
  - [ ] 2.2 Create `User` JPA entity with all fields as specified in the design (`id`, `name`, `email`, `passwordHash`, `role`, `department`, `leaveBalance` defaulting to 20)
    - Annotate with `@Entity`, `@Table(name="users")`, Lombok `@Data`/`@Builder`
    - Implement `UserDetails` interface on `User` for Spring Security integration
    - _Requirements: 1.1, 8.1_
  - [ ] 2.3 Create `LeaveRequest` JPA entity with all fields (`id`, `employee` ManyToOne, `leaveType`, `startDate`, `endDate`, `durationDays`, `reason`, `status`, `appliedDate`, `rejectionReason`)
    - _Requirements: 5.1, 5.7_

- [ ] 3. Create DTOs and custom exception hierarchy
  - [ ] 3.1 Create request DTOs: `RegisterRequest`, `LoginRequest`, `LeaveRequestDto`, `RejectLeaveRequest`
    - Add Bean Validation annotations (`@NotBlank`, `@Email`, `@Size`, `@NotNull`, `@Valid`)
    - _Requirements: 15.1, 15.2, 15.3, 15.4, 15.5, 15.6_
  - [ ] 3.2 Create response DTOs: `AuthResponse`, `LeaveResponse`, `LeaveBalanceResponse`, `UserResponse`, `PaginationResponse<T>`, `AnalyticsResponse`, `ErrorResponse`
    - _Requirements: 2.1, 6.2, 8.1, 12.1, 13.1, 14.1_
  - [ ] 3.3 Create custom exception classes: `UserNotFoundException`, `LeaveNotFoundException`, `DuplicateEmailException`, `LeaveConflictException`, `InvalidLeaveRequestException` (with subclasses `PastDateException`, `InvalidDateRangeException`, `InvalidLeaveStateException`), `InsufficientLeaveBalanceException`
    - _Requirements: 14.2, 14.3, 14.4_

- [ ] 4. Create Spring Data JPA repositories
  - [ ] 4.1 Create `UserRepository` extending `JpaRepository<User, Long>` with methods: `findByEmail`, `existsByEmail`
    - _Requirements: 1.2, 2.3_
  - [ ] 4.2 Create `LeaveRepository` extending `JpaRepository<LeaveRequest, Long>` with methods: `findByEmployeeOrderByAppliedDateDesc` (Pageable), `findByStatusOrderByAppliedDateAsc` (Pageable), `findByEmployeeAndStatusIn` (for overlap check), `countByStatus`, `countByLeaveType`, `countByEmployeeDepartment`
    - _Requirements: 6.1, 11.1, 13.1_

- [ ] 5. Implement JWT service
  - [ ] 5.1 Create `JwtService` interface and `JwtServiceImpl` using `jjwt` 0.12.x
    - Implement `generateToken(UserDetails)`: embed email as subject, role as claim, expiry 24 h, sign with HMAC-SHA256
    - Implement `extractUsername(String)`, `extractRole(String)`, `isTokenValid(String, UserDetails)`, `isTokenExpired(String)`
    - _Requirements: 2.5, 17.1, 17.2, 17.3, 17.5, 17.6_
  - [ ]* 5.2 Write property test for JWT claims round-trip (Property 2)
    - **Property 2: JWT Claims Round-Trip** — for any email and Role, `generateToken` then `extractUsername`/`extractRole` returns the original values
    - **Validates: Requirements 2.5, 2.6, 17.2, 17.4**
    - Test class: `JwtServicePropertyTest`, `@Property(tries = 100)`
  - [ ]* 5.3 Write property test for JWT token uniqueness (Property 3)
    - **Property 3: JWT Token Uniqueness** — for any two distinct emails, generated tokens are distinct
    - **Validates: Requirements 2.7**
    - Test class: `JwtServicePropertyTest`, `@Property(tries = 100)`

- [ ] 6. Implement Spring Security configuration and JWT filter
  - [ ] 6.1 Create `JwtAuthFilter` (`OncePerRequestFilter`): read `Authorization` header, extract Bearer token, validate via `JwtService`, populate `SecurityContextHolder`; return HTTP 401 on any failure
    - _Requirements: 3.1, 3.2, 3.3, 3.4_
  - [ ] 6.2 Create `SecurityConfig` (`@Configuration`): define `SecurityFilterChain` permitting `/api/auth/**` without auth, requiring authentication for all other paths; register `JwtAuthFilter` before `UsernamePasswordAuthenticationFilter`; configure `AuthenticationEntryPoint` and `AccessDeniedHandler` to return JSON (not HTML)
    - _Requirements: 3.5, 4.1, 4.2, 4.3, 4.4, 4.5_
  - [ ]* 6.3 Write property test for JWT invalid token rejection invariant (Property 17)
    - **Property 17: JWT Invalid Token Rejection Invariant** — for any invalid/expired/tampered/absent token, every protected endpoint returns HTTP 401
    - **Validates: Requirements 3.6**
    - Test class: `JwtFilterPropertyTest`, `@Property(tries = 100)`
  - [ ]* 6.4 Write property test for role access control invariant (Property 18)
    - **Property 18: Role Access Control Invariant** — for any role-endpoint combination where the role lacks permission, the system returns HTTP 403
    - **Validates: Requirements 4.6**
    - Test class: `RbacPropertyTest`, `@Property(tries = 100)`

- [ ] 7. Implement GlobalExceptionHandler
  - Create `GlobalExceptionHandler` (`@ControllerAdvice`) mapping all custom exceptions and Spring exceptions to `ErrorResponse` JSON
  - Handle: `UserNotFoundException` → 404, `LeaveNotFoundException` → 404, `DuplicateEmailException` → 409, `LeaveConflictException` → 409, `InvalidLeaveRequestException` → 400, `InsufficientLeaveBalanceException` → 400, `MethodArgumentNotValidException` → 400 (field map), `AccessDeniedException` → 403, `AuthenticationException` → 401
  - Ensure no stack traces or class names are exposed
  - _Requirements: 14.1, 14.2, 14.3, 14.4, 14.5, 14.6_

- [ ] 8. Checkpoint — Ensure all tests pass
  - Ensure all tests pass, ask the user if questions arise.

- [ ] 9. Implement AuthService (registration and login)
  - [ ] 9.1 Create `AuthService` interface and `AuthServiceImpl`
    - `register`: validate unique email (throw `DuplicateEmailException` if duplicate), hash password with BCrypt, set `leaveBalance = 20`, save user, return `AuthResponse` with JWT
    - `login`: load user by email, verify BCrypt password match (throw `AuthenticationException` on mismatch), return `AuthResponse` with JWT
    - _Requirements: 1.1, 1.2, 1.7, 2.1, 2.2, 2.3_
  - [ ]* 9.2 Write property test for password hashing round-trip (Property 1)
    - **Property 1: Password Hashing Round-Trip** — for any plaintext password (length ≥ 8), `BCryptPasswordEncoder.matches(plaintext, storedHash)` returns `true` and `storedHash != plaintext`
    - **Validates: Requirements 1.7**
    - Test class: `PasswordHashingPropertyTest`, `@Property(tries = 100)`
  - [ ]* 9.3 Write property test for registration–login round-trip (Property 4)
    - **Property 4: Registration–Login Round-Trip** — for any valid registration payload, registering then logging in with the same credentials returns a non-null JWT
    - **Validates: Requirements 1.8**
    - Test class: `AuthServicePropertyTest`, `@Property(tries = 100)`

- [ ] 10. Implement AuthController
  - Create `AuthController` with `POST /api/auth/register` and `POST /api/auth/login`
  - Annotate request bodies with `@Valid`; delegate to `AuthService`
  - Return HTTP 201 on register, HTTP 200 on login
  - _Requirements: 1.1, 1.2, 1.3, 1.4, 1.5, 1.6, 2.1, 2.2, 2.3, 2.4_

- [ ] 11. Implement LeaveService — apply and cancel operations
  - [ ] 11.1 Implement `applyLeave` in `LeaveServiceImpl`
    - Validate `startDate` is not in the past (throw `PastDateException`)
    - Validate `endDate >= startDate` (throw `InvalidDateRangeException`)
    - Check for overlapping PENDING/APPROVED requests (throw `LeaveConflictException`)
    - Compute `durationDays = endDate - startDate + 1`
    - Create `LeaveRequest` with status PENDING, `appliedDate = LocalDate.now()`, linked to authenticated employee
    - Return HTTP 201 with `LeaveResponse`
    - _Requirements: 5.1, 5.2, 5.3, 5.4, 5.7, 5.8_
  - [ ]* 11.2 Write property test for leave duration invariant (Property 5)
    - **Property 5: Leave Duration Invariant** — for any valid date pair where `startDate ≤ endDate`, `durationDays == (endDate − startDate + 1)`
    - **Validates: Requirements 5.7**
    - Test class: `LeaveServicePropertyTest`, `@Property(tries = 100)`
  - [ ]* 11.3 Write property test for leave ownership and isolation invariant (Property 6)
    - **Property 6: Leave Ownership and Isolation Invariant** — every `LeaveRequest` in an employee's history has `userId` equal to that employee's ID
    - **Validates: Requirements 5.8, 6.1, 6.4**
    - Test class: `LeaveServicePropertyTest`, `@Property(tries = 100)`
  - [ ] 11.4 Implement `cancelLeave` in `LeaveServiceImpl`
    - Verify leave exists (throw `LeaveNotFoundException`)
    - Verify ownership (throw HTTP 403 / `AccessDeniedException`)
    - Verify status is PENDING (throw `InvalidLeaveStateException` for APPROVED/REJECTED/CANCELLED)
    - Update status to CANCELLED; leave balance unchanged
    - _Requirements: 7.1, 7.2, 7.3, 7.4, 7.5, 7.6_
  - [ ]* 11.5 Write property test for leave state machine invariant (Property 7)
    - **Property 7: Leave State Machine Invariant** — for any `LeaveRequest` with status APPROVED, REJECTED, or CANCELLED, any transition attempt returns an error
    - **Validates: Requirements 7.5, 9.6, 10.6**
    - Test class: `LeaveServicePropertyTest`, `@Property(tries = 100)`

- [ ] 12. Implement LeaveService — approve and reject operations
  - [ ] 12.1 Implement `approveLeave` in `LeaveServiceImpl`
    - Verify leave exists (throw `LeaveNotFoundException`)
    - Verify status is PENDING (throw `InvalidLeaveStateException`)
    - Verify employee balance ≥ `durationDays` (throw `InsufficientLeaveBalanceException`)
    - Update status to APPROVED; deduct `durationDays` from employee's `leaveBalance`
    - _Requirements: 9.1, 9.2, 9.3, 9.4, 9.5, 9.6_
  - [ ]* 12.2 Write property test for balance deduction on approval (Property 10)
    - **Property 10: Balance Deduction on Approval** — for any PENDING request of duration D and balance B ≥ D, after approval `newBalance == B − D`
    - **Validates: Requirements 9.1, 9.5**
    - Test class: `LeaveBalancePropertyTest`, `@Property(tries = 100)`
  - [ ] 12.3 Implement `rejectLeave` in `LeaveServiceImpl`
    - Verify leave exists (throw `LeaveNotFoundException`)
    - Verify status is PENDING (throw `InvalidLeaveStateException`)
    - Update status to REJECTED; store `rejectionReason`; leave balance unchanged
    - _Requirements: 10.1, 10.2, 10.3, 10.4, 10.5, 10.6_
  - [ ]* 12.4 Write property test for balance unchanged on cancellation and rejection (Property 9)
    - **Property 9: Balance Unchanged on Cancellation and Rejection** — cancelling or rejecting a PENDING request leaves `leaveBalance` unchanged
    - **Validates: Requirements 7.6, 10.5**
    - Test class: `LeaveBalancePropertyTest`, `@Property(tries = 100)`
  - [ ]* 12.5 Write property test for balance arithmetic invariant (Property 8)
    - **Property 8: Leave Balance Arithmetic Invariant** — for any sequence of valid operations, `leaveBalance == 20 − sum(durationDays of APPROVED requests)` and is never negative
    - **Validates: Requirements 8.2, 8.3, 9.5**
    - Test class: `LeaveBalancePropertyTest`, `@Property(tries = 100)`

- [ ] 13. Implement LeaveService — query operations (history, pending, analytics)
  - [ ] 13.1 Implement `getMyLeaves` in `LeaveServiceImpl`
    - Return paginated `LeaveResponse` list for authenticated employee, ordered by `appliedDate` descending
    - Map `Page<LeaveRequest>` to `PaginationResponse<LeaveResponse>`
    - _Requirements: 6.1, 6.2, 6.3_
  - [ ] 13.2 Implement `getPendingLeaves` in `LeaveServiceImpl`
    - Return paginated `LeaveResponse` list filtered to status PENDING, ordered by `appliedDate` ascending
    - _Requirements: 11.1, 11.2, 11.3_
  - [ ]* 13.3 Write property test for pending list status filter invariant (Property 11)
    - **Property 11: Pending List Status Filter Invariant** — every record returned by `getPendingLeaves` has status PENDING
    - **Validates: Requirements 11.1, 11.4**
    - Test class: `LeaveServicePropertyTest`, `@Property(tries = 100)`
  - [ ] 13.4 Implement `getAnalytics` in `LeaveServiceImpl`
    - Aggregate counts by `LeaveStatus`, by `Department`, and by `LeaveType` using repository queries
    - Return `AnalyticsResponse`
    - _Requirements: 13.1, 13.2, 13.3_
  - [ ]* 13.5 Write property test for analytics completeness invariant (Property 12)
    - **Property 12: Analytics Completeness Invariant** — sum of counts by status == total records; sum of counts by leave type == total records
    - **Validates: Requirements 13.4, 13.5**
    - Test class: `AnalyticsPropertyTest`, `@Property(tries = 100)`

- [ ] 14. Implement UserService
  - [ ] 14.1 Implement `getLeaveBalance` in `UserServiceImpl`
    - Load user by email; return `LeaveBalanceResponse` with current `leaveBalance`
    - _Requirements: 8.1, 8.4_
  - [ ] 14.2 Implement `getAllEmployees` in `UserServiceImpl`
    - Return paginated `UserResponse` list (name, email, role, department, leaveBalance — no password hash)
    - _Requirements: 12.1, 12.2, 12.5_
  - [ ]* 14.3 Write property test for password hash not exposed in responses (Property 16)
    - **Property 16: Password Hash Not Exposed in Responses** — no `UserResponse` or employee list JSON contains a `password` or `passwordHash` field
    - **Validates: Requirements 12.5**
    - Test class: `UserServicePropertyTest`, `@Property(tries = 100)`

- [ ] 15. Implement REST controllers (Leave and User)
  - [ ] 15.1 Create `LeaveController` with all leave endpoints
    - `POST /api/leaves/apply` (EMPLOYEE) — `@Valid` body, delegate to `applyLeave`, return 201
    - `GET /api/leaves/my-leaves` (EMPLOYEE) — accept `page`/`size` params (default 0/10), delegate to `getMyLeaves`
    - `PUT /api/leaves/{id}/cancel` (EMPLOYEE) — delegate to `cancelLeave`
    - `GET /api/leaves/balance` (EMPLOYEE) — delegate to `getLeaveBalance`
    - `GET /api/leaves/pending` (MANAGER, ADMIN) — paginated, delegate to `getPendingLeaves`
    - `PUT /api/leaves/{id}/approve` (MANAGER, ADMIN) — delegate to `approveLeave`
    - `PUT /api/leaves/{id}/reject` (MANAGER, ADMIN) — `@Valid` body, delegate to `rejectLeave`
    - `GET /api/leaves/analytics` (MANAGER, ADMIN) — delegate to `getAnalytics`
    - _Requirements: 5.1, 6.1, 7.1, 8.1, 9.1, 10.1, 11.1, 13.1, 16.1, 16.2, 16.3_
  - [ ] 15.2 Create `UserController` with `GET /api/users/employees` (MANAGER, ADMIN)
    - Accept `page`/`size` params; validate page size 1–100; delegate to `getAllEmployees`
    - _Requirements: 12.1, 12.2, 16.1, 16.3_

- [ ] 16. Implement pagination utilities and validation
  - [ ] 16.1 Create `PaginationUtils` helper to map `Page<T>` to `PaginationResponse<T>` consistently across all controllers
    - _Requirements: 6.2, 11.2, 12.2, 16.1_
  - [ ]* 16.2 Write property test for pagination page-size invariant (Property 14)
    - **Property 14: Pagination Page-Size Invariant** — for any page size S, the number of elements in any single page ≤ S
    - **Validates: Requirements 16.4**
    - Test class: `PaginationPropertyTest`, `@Property(tries = 100)`
  - [ ]* 16.3 Write property test for pagination completeness and uniqueness invariant (Property 15)
    - **Property 15: Pagination Completeness and Uniqueness Invariant** — iterating all pages yields total elements == `totalElements` and no element appears twice
    - **Validates: Requirements 6.5, 6.6, 11.5, 12.3, 12.4, 16.5, 16.6**
    - Test class: `PaginationPropertyTest`, `@Property(tries = 100)`
  - [ ]* 16.4 Write property test for validation completeness invariant (Property 13)
    - **Property 13: Validation Completeness Invariant** — for any request with N ≥ 1 invalid fields, the HTTP 400 response contains error details for all N fields
    - **Validates: Requirements 15.7**
    - Test class: `ValidationPropertyTest`, `@Property(tries = 100)`

- [ ] 17. Checkpoint — Ensure all backend tests pass
  - Ensure all tests pass, ask the user if questions arise.

- [ ] 18. Set up Angular project structure and core services
  - [ ] 18.1 Generate Angular 17+ standalone application; install Angular Material; configure `provideHttpClient(withInterceptors([...]))` and `provideRouter` in `app.config.ts`
    - Create folder structure: `auth/`, `leave/`, `manager/`, `shared/`, `core/`
    - _Requirements: 20.1, 21.2_
  - [ ] 18.2 Create `AuthService` (Angular) with methods: `login(credentials)`, `register(payload)`, `logout()`, `getToken()`, `getRole()`, `isAuthenticated()`
    - Store JWT in `localStorage`; expose `currentUser$` observable
    - _Requirements: 20.5_
  - [ ] 18.3 Create `JwtInterceptor` (functional interceptor): attach `Authorization: Bearer <token>` to all outgoing requests; on HTTP 401 response clear token and redirect to `/login`
    - _Requirements: 20.3, 20.4_
  - [ ] 18.4 Create `AuthGuard` (functional guard): redirect unauthenticated users to `/login`; redirect EMPLOYEE users attempting manager routes to `/dashboard`
    - _Requirements: 20.1, 20.2, 20.6_

- [ ] 19. Implement Angular authentication components
  - [ ] 19.1 Create `LoginComponent` (standalone, route `/login`): reactive form with email and password fields, inline validation errors, loading state, disable submit during in-flight request
    - On success store token and navigate by role; on error display message
    - _Requirements: 21.3, 21.4_
  - [ ] 19.2 Create `RegisterComponent` (standalone, route `/register`): reactive form with name, email, password, role (select), department fields; inline validation; loading state
    - On success navigate to `/login`; on error display field-level errors from API 400 response
    - _Requirements: 21.3, 21.4_

- [ ] 20. Implement Angular employee-facing components
  - [ ] 20.1 Create `EmployeeDashboardComponent` (standalone, route `/dashboard`, guard: EMPLOYEE): display leave balance, five most recent leave requests, counts by status; show loading indicator; show error with retry on API failure
    - _Requirements: 18.1, 18.2, 18.3, 18.4, 18.5_
  - [ ] 20.2 Create `ApplyLeaveComponent` (standalone, route `/leaves/apply`, guard: EMPLOYEE): reactive form with leaveType (select), startDate, endDate, reason; inline validation; disable submit during request; display success/error feedback
    - _Requirements: 21.3, 21.4_
  - [ ] 20.3 Create `MyLeavesComponent` (standalone, route `/leaves/my-leaves`, guard: EMPLOYEE): paginated table of leave history with status badges; handle empty state; support page navigation
    - _Requirements: 6.1, 6.2, 6.3_

- [ ] 21. Implement Angular manager/admin-facing components
  - [ ] 21.1 Create `ManagerDashboardComponent` (standalone, route `/manager/dashboard`, guard: MANAGER/ADMIN): display pending request count, five most recent pending requests, analytics charts (by status, department, leave type); loading indicator; error with retry
    - _Requirements: 19.1, 19.2, 19.3, 19.4, 19.5_
  - [ ] 21.2 Create `PendingLeavesComponent` (standalone, route `/manager/pending`, guard: MANAGER/ADMIN): paginated table of PENDING requests with approve/reject actions; reject dialog with mandatory reason field; inline validation on reason
    - _Requirements: 11.1, 11.2, 10.1, 10.2, 9.1, 9.2_
  - [ ] 21.3 Create `EmployeeListComponent` (standalone, route `/manager/employees`, guard: MANAGER/ADMIN): paginated table of employees (name, email, role, department, balance)
    - _Requirements: 12.1, 12.2_

- [ ] 22. Implement responsive layout and shared UI components
  - Apply Angular Material responsive grid (`mat-grid-list`, `fxLayout`) across all pages to support 320px–1920px widths without horizontal scroll
  - Create shared `NavbarComponent` with role-aware navigation links and logout button
  - _Requirements: 21.1, 21.2, 20.5_

- [ ] 23. Final checkpoint — Ensure all tests pass
  - Ensure all tests pass, ask the user if questions arise.

---

## Notes

- Tasks marked with `*` are optional and can be skipped for a faster MVP
- Each task references specific requirements for traceability
- Property-based tests use `net.jqwik:jqwik` 1.9.x with `@Property(tries = 100)` and are annotated with `// Feature: employee-leave-management-system, Property N: <property_text>`
- Unit tests use JUnit 5 + Mockito; Angular tests use Jasmine/Karma
- The `jjwt` dependency (0.12.x) must be added to `pom.xml` before tasks 5–6 can be implemented
- All list endpoints default to `page=0, size=10`; page size is capped at 100
- The `User` entity implements `UserDetails` to integrate cleanly with Spring Security's `AuthenticationManager`
- BCrypt password encoding is provided by a `PasswordEncoder` bean in `SecurityConfig`

## Task Dependency Graph

```json
{
  "waves": [
    { "id": 0, "tasks": ["2.1"] },
    { "id": 1, "tasks": ["2.2", "2.3"] },
    { "id": 2, "tasks": ["3.1", "3.2", "3.3", "4.1", "4.2"] },
    { "id": 3, "tasks": ["5.1"] },
    { "id": 4, "tasks": ["5.2", "5.3", "6.1", "6.2"] },
    { "id": 5, "tasks": ["6.3", "6.4", "9.1"] },
    { "id": 6, "tasks": ["9.2", "9.3", "14.1", "14.2"] },
    { "id": 7, "tasks": ["11.1", "14.3"] },
    { "id": 8, "tasks": ["11.2", "11.3", "11.4"] },
    { "id": 9, "tasks": ["11.5", "12.1", "13.1", "13.2"] },
    { "id": 10, "tasks": ["12.2", "12.3", "13.3", "13.4"] },
    { "id": 11, "tasks": ["12.4", "12.5", "13.5", "15.1", "15.2"] },
    { "id": 12, "tasks": ["16.1"] },
    { "id": 13, "tasks": ["16.2", "16.3", "16.4"] },
    { "id": 14, "tasks": ["18.1"] },
    { "id": 15, "tasks": ["18.2", "18.3", "18.4"] },
    { "id": 16, "tasks": ["19.1", "19.2"] },
    { "id": 17, "tasks": ["20.1", "20.2", "20.3"] },
    { "id": 18, "tasks": ["21.1", "21.2", "21.3"] }
  ]
}
```
