# Employee Leave Management System — Complete Technical Implementation Roadmap

## 1. Project Overview

The Employee Leave Management System is a full-stack web application that allows employees to apply for leave and managers/admins to approve or reject requests.

This project demonstrates:

- Full-stack development
- REST API design
- Spring Boot backend architecture
- Angular frontend development
- MySQL database design
- Authentication and authorization using JWT
- Hibernate/JPA ORM concepts
- Form validation
- Role-based access control
- API testing using Postman

---

# 2. Final Architecture

## Frontend

- Angular
- TypeScript
- HTML/CSS
- Angular Material or Bootstrap
- RxJS
- Angular Router
- HTTP Client

## Backend

- Spring Boot
- Spring MVC
- Spring Data JPA
- Spring Security
- JWT Authentication
- Hibernate ORM
- Lombok
- Maven

## Database

- MySQL

## Tools

- IntelliJ IDEA
- VS Code
- Postman
- MySQL Workbench
- Git & GitHub

---

# 3. Features You Need To Build

## Authentication Module

- User registration
- User login
- JWT token generation
- JWT token validation
- Role-based authorization

## Employee Features

- Apply leave
- View leave history
- Cancel leave request
- Check leave balance
- Dashboard

## Manager/Admin Features

- View pending requests
- Approve leave
- Reject leave
- View all employees
- Leave analytics/dashboard

## System Features

- REST APIs
- Exception handling
- Validation
- Pagination
- Secure routes
- Responsive UI

---

# 4. Recommended Development Order

1. Database Design
2. Backend Setup
3. Entity Creation
4. Repository Layer
5. Service Layer
6. Controller Layer
7. Authentication & JWT
8. API Testing
9. Angular Frontend
10. Frontend Integration
11. Deployment

---

# 5. Database Design

## Create Database

```sql
CREATE DATABASE leave_management_system;
```

## Main Tables

### users

| Column        | Type    |
| ------------- | ------- |
| id            | BIGINT  |
| name          | VARCHAR |
| email         | VARCHAR |
| password      | VARCHAR |
| role          | VARCHAR |
| department    | VARCHAR |
| leave_balance | INT     |

### leave_requests

| Column       | Type    |
| ------------ | ------- |
| id           | BIGINT  |
| employee_id  | BIGINT  |
| leave_type   | VARCHAR |
| start_date   | DATE    |
| end_date     | DATE    |
| reason       | TEXT    |
| status       | VARCHAR |
| applied_date | DATE    |

## Relationship

```text
User (1) -------- (Many) LeaveRequest
```

---

# 6. Backend Development (Spring Boot)

## Dependencies Required

- Spring Web
- Spring Data JPA
- Spring Security
- MySQL Driver
- Lombok
- Validation
- JWT library

## Recommended Project Structure

```text
src/main/java/com/example/leave_management
│
├── controller
├── service
├── repository
├── entity
├── dto
├── config
├── security
├── exception
└── util
```

---

# 7. application.properties

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/leave_management_system
spring.datasource.username=root
spring.datasource.password=yourpassword

spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true

server.port=8080
```

---

# 8. Core Backend Concepts

## Important Annotations

- @Entity
- @Table
- @Id
- @GeneratedValue
- @OneToMany
- @ManyToOne
- @RestController
- @Service
- @Repository
- @Autowired

---

# 9. REST APIs

## Authentication APIs

### Register

```http
POST /api/auth/register
```

### Login

```http
POST /api/auth/login
```

## Leave APIs

### Apply Leave

```http
POST /api/leaves/apply
```

### Get Leave History

```http
GET /api/leaves/my-leaves
```

### Approve Leave

```http
PUT /api/leaves/{id}/approve
```

#### Responses

- `200 OK`: Leave approved successfully. Returns a `LeaveResponse` JSON with updated status `APPROVED` and `approvedBy`/`approvedAt` fields populated.
- `404 Not Found`: Leave or approver not found.
- `403 Forbidden`: Caller is not authorized to approve (requires `MANAGER` or `ADMIN`).
- `409 Conflict`: Optimistic lock / concurrent modification detected. This occurs when the leave request was modified (approved, rejected or cancelled) by another process between read and approve attempts. Clients should handle `409` by refetching the leave resource and reattempting the operation if still applicable.

Example `409` ErrorResponse body:

```json
{
  "code": "CONFLICT",
  "message": "Resource was modified by another process. Please retry the operation.",
  "timestamp": "2026-05-19T10:00:00"
}
```

Notes:

- The API uses optimistic locking on `LeaveRequest` to prevent double approvals; the 409 response is the documented contract for frontends to implement retry logic or surface a user-friendly message.
- For long-running approval workflows, prefer reloading the leave list after receiving a 409 to show authoritative state.

### Reject Leave

```http
PUT /api/leaves/{id}/reject
```

---

# 10. JWT Authentication Flow

```text
User logs in
→ Backend validates credentials
→ Backend generates JWT token
→ Frontend stores token
→ Frontend sends token in headers
→ Backend validates token
→ Protected API executes
```

Important classes:

- JwtService
- JwtFilter
- SecurityConfig

---

# 11. Exception Handling

Use:

```java
@ControllerAdvice
```

Custom exceptions:

- UserNotFoundException
- LeaveNotFoundException
- InvalidLeaveRequestException

---

# 12. Validation

Use:

- @NotBlank
- @NotNull
- @Email
- @Size

Example:

```java
@NotBlank
private String name;
```

---

# 13. Angular Frontend

## Angular Folder Structure

```text
src/app
│
├── components
├── services
├── models
├── guards
├── interceptors
├── pages
└── shared
```

## Pages Required

### Authentication

- Login page
- Register page

### Employee Pages

- Dashboard
- Apply leave form
- Leave history

### Manager Pages

- Pending approvals
- Employee list

---
