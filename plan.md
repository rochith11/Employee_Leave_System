## Plan: Migration-First ELMS Sprint

Implement the project starting with deterministic schema control via Flyway, then build schema-aligned JPA entities and repositories. This reduces drift risk and ensures all downstream service/API work uses finalized relationships and columns.

**Steps**
1. Phase A: Flyway foundation (day 1)
   - Add Flyway dependency and enable startup migrations.
   - Create migration directory: `src/main/resources/db/migration`.
   - Add baseline migration `V1__initial_schema.sql` with exact tables:
     - `department(id, dept_name, manager_id, created_at)`
     - `leave_types(id, type_name, max_days_per_year, desc)`
     - `users(id, first_name, last_name, email, password, phone_no, dept_id, role, leave_balance, joining_date, is_active, created_at, updated_at)`
     - `leave_request(id, emp_id, leave_type_id, start_date, end_date, total_days, reason, status, applied_at, approved_at, approved_by, rejection_reason)`
   - Add FK constraints and indexes:
     - `users.dept_id -> department.id`
     - `leave_request.emp_id -> users.id`
     - `leave_request.leave_type_id -> leave_types.id`
     - `leave_request.approved_by -> users.id`
     - Indexes on `dept_id`, `emp_id`, `leave_type_id`, `approved_by`, `status`, `start_date`, `end_date`.
   - Ensure `leave_request.status` is `NOT NULL DEFAULT 'PENDING'`.
   - Add seed migration `V2__seed_reference_data.sql` for baseline departments and leave types.

2. Phase B: Entity layer aligned to schema (depends on Phase A)
   - Create enums:
     - `Role`: `EMPLOYEE`, `MANAGER`, `ADMIN`.
     - `LeaveStatus`: `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`.
   - Create `Department` entity:
     - `id`, `deptName`, `managerId`, `createdAt`.
   - Create `LeaveType` entity:
     - `id`, `typeName`, `maxDaysPerYear`, `description` (mapped to SQL column `desc` safely via `@Column(name = "desc")`).
   - Create `User` entity:
     - `id`, `firstName`, `lastName`, `email`, `password`, `phoneNo`, `department`, `role`, `leaveBalance`, `joiningDate`, `isActive`, `createdAt`, `updatedAt`.
     - `@ManyToOne` for `department` mapped by `dept_id`.
   - Create `LeaveRequest` entity:
     - `id`, `employee`, `leaveType`, `startDate`, `endDate`, `totalDays`, `reason`, `status`, `appliedAt`, `approvedAt`, `approvedBy`, `rejectionReason`.
     - `@ManyToOne` mappings for employee (`emp_id`), leaveType (`leave_type_id`), approvedBy (`approved_by`).
   - Add timestamp handling (`@PrePersist`, `@PreUpdate` or Hibernate annotations) for audit fields.

3. Phase C: Repository contracts (depends on Phase B)
   - `DepartmentRepository`: basic CRUD + lookup by name.
   - `LeaveTypeRepository`: lookup by type name.
   - `UserRepository`:
     - `findByEmail`, `existsByEmail`, `findByDepartmentId`, optional active-user queries.
   - `LeaveRequestRepository`:
     - Employee history pagination.
     - Pending-by-status pagination.
     - Overlap query by employee and date range + active statuses.
     - Analytics aggregations by status, department, leaveType.

4. Phase D: Migration-first verification gate (must pass before services/controllers)
   - App startup applies Flyway migrations cleanly to empty DB.
   - Flyway validate passes on subsequent startups (no checksum mismatch).
   - Entity mappings boot with `ddl-auto=validate` (not `update`) to assert schema parity.
   - Repository smoke tests pass against migrated schema.

5. Phase E: Follow-on implementation handoff
   - After gate passes, start services (`AuthService`, `LeaveService`, `UserService`) and controllers with confidence in stable schema contracts.

**Parallelism / dependency map**
1. `Phase A` blocks all others.
2. `Phase B` and package scaffolding can run in parallel once Phase A SQL is stable.
3. `Phase C` starts after core entities exist; analytics query drafting can begin in parallel with repository scaffolding.
4. `Phase D` is a hard gate before Phase E.

**Relevant files**
- `pom.xml` — add Flyway + dependency alignment.
- `src/main/resources/application.properties` — datasource, Flyway, and JPA validate mode.
- `src/main/resources/db/migration/V1__initial_schema.sql` — full normalized schema.
- `src/main/resources/db/migration/V2__seed_reference_data.sql` — leave types/departments seed.
- `src/main/java/com/example/employee_leave_system/entity/Department.java` — new entity.
- `src/main/java/com/example/employee_leave_system/entity/LeaveType.java` — new entity.
- `src/main/java/com/example/employee_leave_system/entity/User.java` — schema-aligned user entity.
- `src/main/java/com/example/employee_leave_system/entity/LeaveRequest.java` — workflow/audit-ready leave entity.
- `src/main/java/com/example/employee_leave_system/enums/Role.java` — role enum.
- `src/main/java/com/example/employee_leave_system/enums/LeaveStatus.java` — workflow enum.
- `src/main/java/com/example/employee_leave_system/repository/DepartmentRepository.java` — persistence contract.
- `src/main/java/com/example/employee_leave_system/repository/LeaveTypeRepository.java` — persistence contract.
- `src/main/java/com/example/employee_leave_system/repository/UserRepository.java` — persistence contract.
- `src/main/java/com/example/employee_leave_system/repository/LeaveRequestRepository.java` — persistence + analytics contract.

**Verification**
1. Run migration on clean DB and inspect table/constraint/index creation.
2. Start app with `spring.jpa.hibernate.ddl-auto=validate` and confirm no mapping errors.
3. Execute repository integration tests for:
   - User lookup by email/department.
   - Leave overlap detection.
   - Pending queue retrieval.
   - Analytics grouping by status/department/leave type.
4. Re-run startup to ensure Flyway checksum/ordering stability.

**Decisions**
- Migration-first is now the mandatory starting path.
- `LeaveType` is entity-backed through FK, not enum-backed.
- `Department` is mandatory in domain and repository layers.
- `status` remains explicit DB column powering workflow + analytics.

**Out of scope for this sprint**
- Service/controller business rules.
- JWT request filter and endpoint authorization.
- Angular UI integration.
