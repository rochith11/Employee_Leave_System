# Implementation Plan: Employee Leave Management System (ELMS)

## Overview

Implement the Employee Leave Management System (ELMS) incrementally using Spring Boot, MySQL, JWT authentication, and Angular.

The project follows a layered architecture:

- Controller Layer
- Service Layer
- Repository Layer
- Database Layer

Authentication and authorization are handled using Spring Security with JWT.

The frontend is built using Angular standalone components and Angular Material.

---

# Project Structure

## Backend Structure

Generated using Spring Boot Initializr.

```text
src/main/java/com/example/employee_leave_system
│
├── config
├── controller
├── dto
├── entity
├── enums
├── exception
├── repository
├── security
├── service
│   ├── impl
├── util
└── EmployeeLeaveSystemApplication.java
```

## Resources Structure

```text
src/main/resources
├── static
├── templates
└── application.properties
```

## Test Structure

```text
src/test/java/com/example/employee_leave_system
```

---

# Technology Stack

## Backend

- Java 17+
- Spring Boot
- Spring Security
- Spring Data JPA
- Hibernate
- JWT Authentication
- Maven

## Database

- MySQL

## Frontend

- Angular 17+
- Angular Material
- RxJS

## Testing

- JUnit 5
- Mockito
- jqwik

---

# Database Schema

## users

```sql
id
first_name
last_name
email
password
phone_no
dept_id
role
leave_balance
joining_date
is_active
created_at
updated_at
```

## department

```sql
id
dept_name
manager_id
created_at
```

## leave_types

```sql
id
type_name
max_days_per_year
desc
```

## leave_request

```sql
id
emp_id
leave_type_id
start_date
end_date
total_days
reason
status
applied_at
approved_at
approved_by
rejection_reason
```

---

# Database Relationships

```text
users.dept_id -> department.id
leave_request.emp_id -> users.id
leave_request.leave_type_id -> leave_types.id
leave_request.approved_by -> users.id
```

---

# Recommended SQL Update

```sql
ALTER TABLE leave_request
ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PENDING';
```

---

# Tasks

## 1. Configure Project Dependencies and Properties

- [ ] Add Spring Security
- [ ] Add JWT dependencies
- [ ] Add MySQL Driver
- [ ] Add Lombok
- [ ] Add Validation Starter
- [ ] Add Spring Data JPA
- [ ] Add jqwik and H2

### Configure application.properties

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/employee_leave_system
spring.datasource.username=root
spring.datasource.password=your_password

spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true

jwt.secret=your_secret_key
jwt.expiration=86400000
```

---

## 2. Create Enums

### 2.1 Role Enum

- [ ] EMPLOYEE
- [ ] MANAGER
- [ ] ADMIN

### 2.2 LeaveStatus Enum

- [ ] PENDING
- [ ] APPROVED
- [ ] REJECTED
- [ ] CANCELLED

---

## 3. Create JPA Entities

### 3.1 Department Entity

Fields:
- id
- deptName
- managerId
- createdAt

Relationships:
- OneToMany with User

### 3.2 LeaveType Entity

Fields:
- id
- typeName
- maxDaysPerYear
- description

### 3.3 User Entity

Fields:
- id
- firstName
- lastName
- email
- password
- phoneNo
- department
- role
- leaveBalance
- joiningDate
- isActive
- createdAt
- updatedAt

Relationships:
- department -> ManyToOne(Department)

### 3.4 LeaveRequest Entity

Fields:
- id
- employee
- leaveType
- startDate
- endDate
- totalDays
- reason
- status
- appliedAt
- approvedAt
- approvedBy
- rejectionReason

Relationships:
- employee -> ManyToOne(User)
- leaveType -> ManyToOne(LeaveType)
- approvedBy -> ManyToOne(User)

---

## 4. Create DTOs

### Request DTOs

- [ ] RegisterRequest
- [ ] LoginRequest
- [ ] LeaveRequestDto
- [ ] RejectLeaveRequest

### Response DTOs

- [ ] AuthResponse
- [ ] LeaveResponse
- [ ] LeaveBalanceResponse
- [ ] UserResponse
- [ ] ErrorResponse
- [ ] PaginationResponse

---

## 5. Create Repositories

### UserRepository

```java
Optional<User> findByEmail(String email);
boolean existsByEmail(String email);
List<User> findByDepartmentId(Long deptId);
```

### LeaveRequestRepository

```java
Page<LeaveRequest> findByEmployeeId(Long employeeId, Pageable pageable);

Page<LeaveRequest> findByStatus(
    LeaveStatus status,
    Pageable pageable
);
```

---

## 6. Implement Security

- [ ] Configure Spring Security
- [ ] Configure JWT Authentication Filter
- [ ] Configure AuthenticationEntryPoint
- [ ] Configure AccessDeniedHandler
- [ ] Add BCryptPasswordEncoder
- [ ] Configure Stateless Session Management
- [ ] Configure CORS

---

## 7. Implement Services

### AuthService

- [ ] Register User
- [ ] Login User
- [ ] Generate JWT
- [ ] Validate JWT

### LeaveService

- [ ] Apply Leave
- [ ] Cancel Leave
- [ ] Approve Leave
- [ ] Reject Leave
- [ ] View Leave History
- [ ] View Pending Leaves
- [ ] View Analytics

### UserService

- [ ] Get Leave Balance
- [ ] Get Employee List

---

## 8. Implement Controllers

### AuthController

Endpoints:
- POST /api/auth/register
- POST /api/auth/login

### LeaveController

Endpoints:
- POST /api/leaves/apply
- GET /api/leaves/my-leaves
- PUT /api/leaves/{id}/cancel
- GET /api/leaves/pending
- PUT /api/leaves/{id}/approve
- PUT /api/leaves/{id}/reject
- GET /api/leaves/analytics
- GET /api/leaves/balance

### UserController

Endpoints:
- GET /api/users/employees

---

## 9. Implement Exception Handling

- [ ] GlobalExceptionHandler
- [ ] UserNotFoundException
- [ ] LeaveNotFoundException
- [ ] DuplicateEmailException
- [ ] InvalidLeaveRequestException
- [ ] LeaveConflictException
- [ ] InsufficientLeaveBalanceException

---

## 10. Testing

### Backend Testing

- [ ] Unit Testing using JUnit 5
- [ ] Mockito Testing
- [ ] Property Testing using jqwik

### Frontend Testing

- [ ] Jasmine
- [ ] Karma

---

## 11. Angular Frontend Setup

- [ ] Generate Angular Project
- [ ] Configure Angular Material
- [ ] Configure Routing
- [ ] Configure JWT Interceptor
- [ ] Configure Auth Guard

---

## 12. Angular Components

### Authentication

- [ ] LoginComponent
- [ ] RegisterComponent

### Employee Components

- [ ] EmployeeDashboardComponent
- [ ] ApplyLeaveComponent
- [ ] MyLeavesComponent

### Manager/Admin Components

- [ ] ManagerDashboardComponent
- [ ] PendingLeavesComponent
- [ ] EmployeeListComponent

---

## 13. Shared UI Components

- [ ] NavbarComponent
- [ ] Shared Error Component
- [ ] Loading Spinner
- [ ] Pagination Component

---

## 14. Final Checklist

- [ ] All backend APIs tested
- [ ] JWT authentication working
- [ ] Role-based access working
- [ ] MySQL schema synced
- [ ] Angular frontend connected
- [ ] Responsive UI completed
- [ ] Exception handling completed
- [ ] Validation completed
- [ ] Deployment ready

---

# Final Architecture

## Frontend

- Angular
- Angular Material
- JWT Authentication

## Backend

- Spring Boot
- Spring Security
- Spring Data JPA
- Hibernate
- JWT

## Database

- MySQL

## Testing

- JUnit 5
- Mockito
- jqwik
