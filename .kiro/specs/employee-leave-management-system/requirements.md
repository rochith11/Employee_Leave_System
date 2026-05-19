# Requirements Document

## Introduction

The Employee Leave Management System (ELMS) is an enterprise-grade full-stack web application that enables employees to apply for and manage leave requests, while providing managers and administrators with tools to review, approve, or reject those requests. The system enforces role-based access control, maintains accurate leave balances, and exposes a secure REST API consumed by an Angular frontend. The backend is built with Spring Boot 4.0.6 on Java 25, persisting data in MySQL via Spring Data JPA, and secured with JWT-based authentication. The frontend is built with Angular using Angular Material or Bootstrap for a responsive UI.

---

## Glossary

- **ELMS**: Employee Leave Management System — the system described in this document.
- **User**: Any authenticated principal registered in the system.
- **Employee**: A User with the EMPLOYEE role who can apply for and manage their own leave requests.
- **Manager**: A User with the MANAGER role who can review and act on leave requests within their scope.
- **Admin**: A User with the ADMIN role who has full system access including user management and analytics.
- **Leave_Request**: A record representing an Employee's request for time off, containing leave type, date range, reason, and status.
- **Leave_Balance**: The integer count of remaining leave days available to an Employee.
- **JWT**: JSON Web Token — a signed, self-contained token used for stateless authentication.
- **Auth_Service**: The backend component responsible for user registration, login, and JWT issuance.
- **JWT_Service**: The backend component responsible for JWT generation, signing, parsing, and validation.
- **JWT_Filter**: The Spring Security filter that intercepts HTTP requests and validates the JWT before granting access.
- **Leave_Service**: The backend component responsible for leave request business logic including apply, cancel, approve, and reject operations.
- **User_Service**: The backend component responsible for user profile and leave balance management.
- **Leave_Repository**: The Spring Data JPA repository for Leave_Request persistence.
- **User_Repository**: The Spring Data JPA repository for User persistence.
- **Exception_Handler**: The global @ControllerAdvice component that intercepts exceptions and returns structured error responses.
- **Validator**: The Spring Validation component that enforces input constraints on incoming DTOs.
- **Pagination_Response**: A structured response object containing a page of results, total element count, total page count, current page number, and page size.
- **Leave_Status**: An enumeration of leave request states: PENDING, APPROVED, REJECTED, CANCELLED.
- **Leave_Type**: An enumeration of leave categories: ANNUAL, SICK, CASUAL, MATERNITY, PATERNITY, UNPAID.
- **Role**: An enumeration of user authorization levels: EMPLOYEE, MANAGER, ADMIN.
- **Department**: A string identifier grouping employees into organizational units.
- **Angular_App**: The Angular frontend application that consumes the ELMS REST API.
- **Auth_Guard**: The Angular route guard that prevents unauthenticated or unauthorized navigation.
- **HTTP_Interceptor**: The Angular HTTP interceptor that attaches the JWT Bearer token to outgoing API requests.
- **Dashboard**: A UI page presenting a summary of relevant data for the authenticated User's role.

---

## Requirements

### Requirement 1: User Registration

**User Story:** As a new user, I want to register an account with my name, email, password, role, and department, so that I can access the system with appropriate permissions.

#### Acceptance Criteria

1. WHEN a registration request is received with a unique email, valid name, valid password, valid role, and valid department, THE Auth_Service SHALL create a new User record with the provided details, a hashed password, and an initial Leave_Balance of 20 days, and return HTTP 201.
2. WHEN a registration request is received with an email that already exists in the system, THE Auth_Service SHALL return HTTP 409 with an error message indicating the email is already registered.
3. WHEN a registration request is received with a missing or blank name field, THE Validator SHALL return HTTP 400 with a descriptive validation error message.
4. WHEN a registration request is received with an email field that does not conform to standard email format, THE Validator SHALL return HTTP 400 with a descriptive validation error message.
5. WHEN a registration request is received with a password shorter than 8 characters, THE Validator SHALL return HTTP 400 with a descriptive validation error message.
6. WHEN a registration request is received with a role value not in the Role enumeration, THE Validator SHALL return HTTP 400 with a descriptive validation error message.
7. THE Auth_Service SHALL store all passwords as bcrypt hashes and SHALL NOT store plaintext passwords.
8. FOR ALL valid registration inputs, registering a user and then logging in with the same credentials SHALL succeed and return a valid JWT (round-trip property).

---

### Requirement 2: User Login and JWT Issuance

**User Story:** As a registered user, I want to log in with my email and password, so that I receive a JWT token to authenticate subsequent API requests.

#### Acceptance Criteria

1. WHEN a login request is received with a valid email and correct password, THE Auth_Service SHALL return HTTP 200 with a JWT token, the user's name, email, and role.
2. WHEN a login request is received with a valid email and incorrect password, THE Auth_Service SHALL return HTTP 401 with an error message indicating invalid credentials.
3. WHEN a login request is received with an email that does not exist in the system, THE Auth_Service SHALL return HTTP 401 with an error message indicating invalid credentials.
4. WHEN a login request is received with a missing or blank email or password field, THE Validator SHALL return HTTP 400 with a descriptive validation error message.
5. THE JWT_Service SHALL generate JWT tokens containing the user's email as the subject, the user's role as a claim, and an expiration time of 24 hours from issuance.
6. FOR ALL valid user credentials, the claims extracted by JWT_Service from the generated token SHALL equal the claims that were embedded at generation time (round-trip property).
7. FOR ALL pairs of distinct users, the JWT tokens generated for each user SHALL be distinct.

---

### Requirement 3: JWT Authentication and Route Protection

**User Story:** As the system, I want every protected API endpoint to require a valid JWT, so that only authenticated users can access system resources.

#### Acceptance Criteria

1. WHEN an HTTP request is received for a protected endpoint without an Authorization header, THE JWT_Filter SHALL reject the request with HTTP 401.
2. WHEN an HTTP request is received for a protected endpoint with a malformed or tampered JWT, THE JWT_Filter SHALL reject the request with HTTP 401.
3. WHEN an HTTP request is received for a protected endpoint with an expired JWT, THE JWT_Filter SHALL reject the request with HTTP 401.
4. WHEN an HTTP request is received for a protected endpoint with a valid, non-expired JWT, THE JWT_Filter SHALL extract the user's identity and role and allow the request to proceed to the target controller.
5. THE ELMS SHALL expose the following endpoints without authentication: POST /api/auth/register and POST /api/auth/login.
6. FOR ALL requests to protected endpoints with an invalid JWT, THE JWT_Filter SHALL return HTTP 401 regardless of the endpoint path or HTTP method (invariant: no protected endpoint is accessible without a valid token).

---

### Requirement 4: Role-Based Access Control

**User Story:** As the system, I want to enforce role-based access control on all API endpoints, so that users can only perform actions permitted by their assigned role.

#### Acceptance Criteria

1. WHEN an authenticated EMPLOYEE attempts to access a manager-only endpoint (approve, reject, view all employees, analytics), THE ELMS SHALL return HTTP 403.
2. WHEN an authenticated MANAGER attempts to access an admin-only endpoint, THE ELMS SHALL return HTTP 403.
3. WHEN an authenticated EMPLOYEE accesses employee-permitted endpoints (apply, my-leaves, cancel, balance), THE ELMS SHALL process the request normally.
4. WHEN an authenticated MANAGER accesses manager-permitted endpoints (pending requests, approve, reject, employee list, analytics), THE ELMS SHALL process the request normally.
5. WHEN an authenticated ADMIN accesses any endpoint, THE ELMS SHALL process the request normally.
6. FOR ALL role and endpoint combinations where access is not permitted, THE ELMS SHALL return HTTP 403 (invariant: role boundaries are never violated).

---

### Requirement 5: Apply for Leave

**User Story:** As an Employee, I want to submit a leave request specifying the leave type, start date, end date, and reason, so that my manager can review and act on it.

#### Acceptance Criteria

1. WHEN an authenticated EMPLOYEE submits a leave request with a valid leave type, a start date not in the past, an end date greater than or equal to the start date, and a non-blank reason, THE Leave_Service SHALL create a new Leave_Request record with status PENDING, record the applied date as the current date, and return HTTP 201 with the created Leave_Request.
2. WHEN an authenticated EMPLOYEE submits a leave request where the start date is in the past, THE Leave_Service SHALL return HTTP 400 with an error message indicating past dates are not allowed.
3. WHEN an authenticated EMPLOYEE submits a leave request where the end date is before the start date, THE Leave_Service SHALL return HTTP 400 with an error message indicating the date range is invalid.
4. WHEN an authenticated EMPLOYEE submits a leave request whose date range overlaps with an existing PENDING or APPROVED leave request for the same employee, THE Leave_Service SHALL return HTTP 409 with an error message indicating a conflicting leave request exists.
5. WHEN an authenticated EMPLOYEE submits a leave request with a leave type not in the Leave_Type enumeration, THE Validator SHALL return HTTP 400 with a descriptive validation error message.
6. WHEN an authenticated EMPLOYEE submits a leave request with a blank reason field, THE Validator SHALL return HTTP 400 with a descriptive validation error message.
7. FOR ALL valid leave requests, the duration in days stored SHALL equal (end_date - start_date + 1), preserving the inclusive date range invariant.
8. FOR ALL valid leave requests submitted by an Employee, the Leave_Request record SHALL reference the authenticated Employee's user ID (ownership invariant).

---

### Requirement 6: View Leave History

**User Story:** As an Employee, I want to view my own leave request history with pagination, so that I can track the status of all my past and current requests.

#### Acceptance Criteria

1. WHEN an authenticated EMPLOYEE requests their leave history, THE Leave_Service SHALL return only Leave_Request records belonging to the authenticated Employee, ordered by applied_date descending.
2. WHEN an authenticated EMPLOYEE requests their leave history with pagination parameters (page number and page size), THE Leave_Service SHALL return a Pagination_Response containing the correct page of results, total element count, total page count, current page number, and page size.
3. WHEN an authenticated EMPLOYEE requests their leave history and no leave requests exist for that employee, THE Leave_Service SHALL return HTTP 200 with an empty list.
4. FOR ALL pages of leave history results, no Leave_Request belonging to a different Employee SHALL appear in the response (isolation invariant).
5. FOR ALL paginated leave history responses, the sum of element counts across all pages SHALL equal the total element count reported in the Pagination_Response (pagination completeness invariant).
6. FOR ALL paginated leave history responses, no Leave_Request SHALL appear on more than one page (pagination uniqueness invariant).

---

### Requirement 7: Cancel a Pending Leave Request

**User Story:** As an Employee, I want to cancel a leave request that is still pending, so that I can withdraw a request I no longer need.

#### Acceptance Criteria

1. WHEN an authenticated EMPLOYEE requests cancellation of a Leave_Request with status PENDING that belongs to the authenticated Employee, THE Leave_Service SHALL update the Leave_Request status to CANCELLED and return HTTP 200 with the updated Leave_Request.
2. WHEN an authenticated EMPLOYEE requests cancellation of a Leave_Request with status APPROVED, REJECTED, or CANCELLED, THE Leave_Service SHALL return HTTP 400 with an error message indicating the request cannot be cancelled in its current state.
3. WHEN an authenticated EMPLOYEE requests cancellation of a Leave_Request that does not belong to the authenticated Employee, THE Leave_Service SHALL return HTTP 403.
4. WHEN an authenticated EMPLOYEE requests cancellation of a Leave_Request ID that does not exist, THE Leave_Service SHALL return HTTP 404.
5. FOR ALL Leave_Requests in APPROVED, REJECTED, or CANCELLED status, a cancellation attempt SHALL always return an error (state machine invariant: only PENDING → CANCELLED is a valid transition for employees).
6. FOR ALL cancellation operations on a PENDING Leave_Request, the Leave_Balance of the Employee SHALL remain unchanged (balance is only affected by approval/rejection, not cancellation of pending requests).

---

### Requirement 8: Check Leave Balance

**User Story:** As an Employee, I want to view my current leave balance, so that I know how many leave days I have remaining.

#### Acceptance Criteria

1. WHEN an authenticated EMPLOYEE requests their leave balance, THE User_Service SHALL return the Employee's current Leave_Balance value and HTTP 200.
2. FOR ALL Employees, the Leave_Balance SHALL satisfy the invariant: Leave_Balance = initial_balance - sum(duration_days of all APPROVED Leave_Requests for that Employee).
3. FOR ALL Employees, the Leave_Balance SHALL never be negative after any sequence of valid system operations (non-negativity invariant).
4. WHEN an authenticated EMPLOYEE's Leave_Balance is zero and a leave approval would result in a negative balance, THE Leave_Service SHALL return HTTP 400 with an error message indicating insufficient leave balance.

---

### Requirement 9: Approve Leave Request

**User Story:** As a Manager or Admin, I want to approve a pending leave request, so that the employee's leave is officially granted and their balance is updated.

#### Acceptance Criteria

1. WHEN an authenticated MANAGER or ADMIN approves a Leave_Request with status PENDING and the Employee has sufficient Leave_Balance to cover the request duration, THE Leave_Service SHALL update the Leave_Request status to APPROVED, deduct the leave duration from the Employee's Leave_Balance, and return HTTP 200 with the updated Leave_Request.
2. WHEN an authenticated MANAGER or ADMIN approves a Leave_Request with status PENDING and the Employee's Leave_Balance is less than the request duration, THE Leave_Service SHALL return HTTP 400 with an error message indicating insufficient leave balance.
3. WHEN an authenticated MANAGER or ADMIN attempts to approve a Leave_Request with status APPROVED, REJECTED, or CANCELLED, THE Leave_Service SHALL return HTTP 400 with an error message indicating the request is not in a pending state.
4. WHEN an authenticated MANAGER or ADMIN attempts to approve a Leave_Request ID that does not exist, THE Leave_Service SHALL return HTTP 404.
5. FOR ALL approval operations, the Employee's Leave_Balance after approval SHALL equal the Leave_Balance before approval minus the leave duration in days (balance deduction invariant).
6. FOR ALL Leave_Requests in APPROVED, REJECTED, or CANCELLED status, an approval attempt SHALL always return an error (state machine invariant: only PENDING → APPROVED is a valid approval transition).

---

### Requirement 10: Reject Leave Request

**User Story:** As a Manager or Admin, I want to reject a pending leave request with a mandatory reason, so that the employee is informed why their request was denied.

#### Acceptance Criteria

1. WHEN an authenticated MANAGER or ADMIN rejects a Leave_Request with status PENDING and provides a non-blank rejection reason, THE Leave_Service SHALL update the Leave_Request status to REJECTED, store the rejection reason, and return HTTP 200 with the updated Leave_Request.
2. WHEN an authenticated MANAGER or ADMIN rejects a Leave_Request with status PENDING but provides a blank or missing rejection reason, THE Validator SHALL return HTTP 400 with a descriptive validation error message.
3. WHEN an authenticated MANAGER or ADMIN attempts to reject a Leave_Request with status APPROVED, REJECTED, or CANCELLED, THE Leave_Service SHALL return HTTP 400 with an error message indicating the request is not in a pending state.
4. WHEN an authenticated MANAGER or ADMIN attempts to reject a Leave_Request ID that does not exist, THE Leave_Service SHALL return HTTP 404.
5. FOR ALL rejection operations on a PENDING Leave_Request, the Employee's Leave_Balance SHALL remain unchanged (balance is not affected by rejection).
6. FOR ALL Leave_Requests in APPROVED, REJECTED, or CANCELLED status, a rejection attempt SHALL always return an error (state machine invariant: only PENDING → REJECTED is a valid rejection transition).

---

### Requirement 11: View Pending Leave Requests (Manager/Admin)

**User Story:** As a Manager or Admin, I want to view all pending leave requests with pagination, so that I can efficiently review and act on outstanding requests.

#### Acceptance Criteria

1. WHEN an authenticated MANAGER or ADMIN requests the list of pending leave requests, THE Leave_Service SHALL return only Leave_Request records with status PENDING, ordered by applied_date ascending.
2. WHEN an authenticated MANAGER or ADMIN requests pending leave requests with pagination parameters, THE Leave_Service SHALL return a Pagination_Response containing the correct page of results, total element count, total page count, current page number, and page size.
3. WHEN no pending leave requests exist, THE Leave_Service SHALL return HTTP 200 with an empty list.
4. FOR ALL pages of pending leave request results, every returned Leave_Request SHALL have status PENDING (status filter invariant).
5. FOR ALL paginated pending leave request responses, the sum of element counts across all pages SHALL equal the total element count reported in the Pagination_Response (pagination completeness invariant).

---

### Requirement 12: View All Employees (Manager/Admin)

**User Story:** As a Manager or Admin, I want to view a paginated list of all employees, so that I can manage the workforce and review employee details.

#### Acceptance Criteria

1. WHEN an authenticated MANAGER or ADMIN requests the list of all employees, THE User_Service SHALL return a Pagination_Response containing User records with their name, email, role, department, and leave balance.
2. WHEN an authenticated MANAGER or ADMIN requests the employee list with pagination parameters, THE User_Service SHALL return the correct page of results with accurate pagination metadata.
3. FOR ALL paginated employee list responses, no User record SHALL appear on more than one page (pagination uniqueness invariant).
4. FOR ALL paginated employee list responses, the sum of element counts across all pages SHALL equal the total employee count in the system (pagination completeness invariant).
5. THE User_Service SHALL NOT include password hashes in any employee list response.

---

### Requirement 13: Leave Analytics Dashboard (Manager/Admin)

**User Story:** As a Manager or Admin, I want to view leave analytics including counts by status, by department, and by leave type, so that I can make informed workforce planning decisions.

#### Acceptance Criteria

1. WHEN an authenticated MANAGER or ADMIN requests the analytics dashboard, THE Leave_Service SHALL return aggregate counts of Leave_Requests grouped by Leave_Status (PENDING, APPROVED, REJECTED, CANCELLED).
2. WHEN an authenticated MANAGER or ADMIN requests the analytics dashboard, THE Leave_Service SHALL return aggregate counts of Leave_Requests grouped by Department.
3. WHEN an authenticated MANAGER or ADMIN requests the analytics dashboard, THE Leave_Service SHALL return aggregate counts of Leave_Requests grouped by Leave_Type.
4. FOR ALL analytics responses, the sum of counts across all Leave_Status groups SHALL equal the total number of Leave_Request records in the system (analytics completeness invariant).
5. FOR ALL analytics responses, the sum of counts across all Leave_Type groups SHALL equal the total number of Leave_Request records in the system (analytics completeness invariant).

---

### Requirement 14: Global Exception Handling

**User Story:** As a client of the API, I want all errors to return a consistent, structured JSON response, so that I can reliably parse and display error information.

#### Acceptance Criteria

1. WHEN any unhandled exception occurs during request processing, THE Exception_Handler SHALL return a JSON error response containing an HTTP status code, a human-readable message, and a timestamp.
2. WHEN a resource is not found (UserNotFoundException, LeaveNotFoundException), THE Exception_Handler SHALL return HTTP 404 with a descriptive message.
3. WHEN a business rule is violated (InvalidLeaveRequestException), THE Exception_Handler SHALL return HTTP 400 with a descriptive message.
4. WHEN an access control violation occurs, THE Exception_Handler SHALL return HTTP 403 with a descriptive message.
5. WHEN a validation constraint is violated on a request body, THE Exception_Handler SHALL return HTTP 400 with a map of field names to their respective validation error messages.
6. THE Exception_Handler SHALL NOT expose internal stack traces, class names, or implementation details in any error response.

---

### Requirement 15: Input Validation

**User Story:** As the system, I want all incoming API request bodies to be validated before processing, so that invalid data never reaches the business logic layer.

#### Acceptance Criteria

1. THE Validator SHALL enforce that the name field in registration and user update requests is not blank and does not exceed 100 characters.
2. THE Validator SHALL enforce that the email field in all requests conforms to standard RFC 5321 email address format.
3. THE Validator SHALL enforce that the password field in registration requests is at least 8 characters long.
4. THE Validator SHALL enforce that the start_date and end_date fields in leave requests are not null.
5. THE Validator SHALL enforce that the reason field in leave requests is not blank and does not exceed 500 characters.
6. THE Validator SHALL enforce that the rejection reason field in reject requests is not blank and does not exceed 500 characters.
7. FOR ALL requests with at least one invalid field, THE Validator SHALL return HTTP 400 with error details for every invalid field in a single response (complete validation reporting invariant).

---

### Requirement 16: Pagination

**User Story:** As a client of the API, I want all list endpoints to support pagination, so that large datasets are returned in manageable chunks without degrading performance.

#### Acceptance Criteria

1. THE ELMS SHALL support page and size query parameters on all list endpoints, defaulting to page 0 and size 10 when not provided.
2. WHEN a page number beyond the last available page is requested, THE ELMS SHALL return HTTP 200 with an empty list and accurate pagination metadata reflecting the total count.
3. WHEN a page size less than 1 or greater than 100 is requested, THE ELMS SHALL return HTTP 400 with a descriptive validation error message.
4. FOR ALL paginated responses, the number of elements in the returned list SHALL be less than or equal to the requested page size (page size invariant).
5. FOR ALL paginated responses across consecutive pages, no element SHALL appear on more than one page (uniqueness invariant).
6. FOR ALL paginated responses, the total element count in the metadata SHALL remain consistent across all pages of the same query (consistency invariant).

---

### Requirement 17: JWT Token Serialization and Deserialization

**User Story:** As the system, I want JWT tokens to reliably encode and decode user identity and role claims, so that authentication state is preserved accurately across requests.

#### Acceptance Criteria

1. THE JWT_Service SHALL generate JWT tokens signed with a secret key using the HMAC-SHA256 algorithm.
2. WHEN a JWT token is generated for a User, THE JWT_Service SHALL embed the user's email as the subject claim and the user's Role as a custom claim.
3. WHEN a valid JWT token is parsed by JWT_Service, THE JWT_Service SHALL extract the subject and role claims without error.
4. FOR ALL valid User credentials, the email and role extracted from the JWT token generated for that User SHALL equal the email and role of the User at token generation time (round-trip property: generate → parse → extract claims = original claims).
5. WHEN a JWT token's expiration time has passed, THE JWT_Service SHALL throw an exception indicating the token is expired.
6. WHEN a JWT token's signature does not match the server's secret key, THE JWT_Service SHALL throw an exception indicating the token is invalid.

---

### Requirement 18: Employee Dashboard

**User Story:** As an Employee, I want a dashboard that summarizes my leave balance, recent leave requests, and request status counts, so that I can quickly understand my leave situation.

#### Acceptance Criteria

1. WHEN an authenticated EMPLOYEE accesses the employee dashboard, THE Angular_App SHALL display the Employee's current Leave_Balance.
2. WHEN an authenticated EMPLOYEE accesses the employee dashboard, THE Angular_App SHALL display the Employee's five most recent Leave_Requests with their status.
3. WHEN an authenticated EMPLOYEE accesses the employee dashboard, THE Angular_App SHALL display counts of the Employee's Leave_Requests grouped by Leave_Status.
4. WHILE the dashboard data is loading, THE Angular_App SHALL display a loading indicator to the user.
5. IF the API request for dashboard data fails, THE Angular_App SHALL display a user-friendly error message and provide a retry option.

---

### Requirement 19: Manager/Admin Dashboard

**User Story:** As a Manager or Admin, I want a dashboard that shows pending request counts, recent activity, and leave analytics, so that I can efficiently manage workforce leave.

#### Acceptance Criteria

1. WHEN an authenticated MANAGER or ADMIN accesses the manager dashboard, THE Angular_App SHALL display the count of currently PENDING Leave_Requests.
2. WHEN an authenticated MANAGER or ADMIN accesses the manager dashboard, THE Angular_App SHALL display the five most recently submitted PENDING Leave_Requests.
3. WHEN an authenticated MANAGER or ADMIN accesses the manager dashboard, THE Angular_App SHALL display leave analytics charts showing counts by Leave_Status, by Department, and by Leave_Type.
4. WHILE the dashboard data is loading, THE Angular_App SHALL display a loading indicator to the user.
5. IF the API request for dashboard data fails, THE Angular_App SHALL display a user-friendly error message and provide a retry option.

---

### Requirement 20: Angular Route Guards and HTTP Interceptor

**User Story:** As the Angular frontend, I want route guards to prevent unauthorized navigation and an HTTP interceptor to attach JWT tokens to all API requests, so that the UI enforces the same security model as the backend.

#### Acceptance Criteria

1. WHEN an unauthenticated user attempts to navigate to any protected Angular route, THE Auth_Guard SHALL redirect the user to the login page.
2. WHEN an authenticated EMPLOYEE attempts to navigate to a manager-only Angular route, THE Auth_Guard SHALL redirect the user to the employee dashboard.
3. WHEN an authenticated user makes an API request, THE HTTP_Interceptor SHALL attach the stored JWT token as a Bearer token in the Authorization header of the request.
4. WHEN the backend returns HTTP 401 for any API request, THE HTTP_Interceptor SHALL clear the stored JWT token and redirect the user to the login page.
5. WHEN a user logs out, THE Angular_App SHALL remove the stored JWT token from local storage and redirect the user to the login page.
6. FOR ALL protected Angular routes, navigation SHALL only succeed when the authenticated user's role has permission for that route (role-based navigation invariant).

---

### Requirement 21: Responsive UI

**User Story:** As a user, I want the Angular frontend to be fully usable on both desktop and mobile screen sizes, so that I can manage leave requests from any device.

#### Acceptance Criteria

1. THE Angular_App SHALL render all pages correctly on screen widths from 320px (mobile) to 1920px (desktop) without horizontal scrolling or content overflow.
2. THE Angular_App SHALL use Angular Material or Bootstrap responsive grid components to adapt layouts for mobile, tablet, and desktop viewports.
3. WHILE a form submission is in progress, THE Angular_App SHALL disable the submit button to prevent duplicate submissions.
4. IF a form field fails client-side validation, THE Angular_App SHALL display an inline error message adjacent to the invalid field before the form is submitted.
