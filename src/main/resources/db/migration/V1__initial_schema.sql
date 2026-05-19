CREATE TABLE department (
    id BIGINT NOT NULL AUTO_INCREMENT,
    dept_name VARCHAR(100) NOT NULL,
    manager_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_department_dept_name (dept_name)
);

CREATE TABLE leave_types (
    id BIGINT NOT NULL AUTO_INCREMENT,
    type_name VARCHAR(100) NOT NULL,
    max_days_per_year INT NOT NULL,
    `desc` VARCHAR(255) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_leave_types_type_name (type_name)
);

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    phone_no VARCHAR(20) NULL,
    dept_id BIGINT NOT NULL,
    role VARCHAR(30) NOT NULL,
    leave_balance INT NOT NULL DEFAULT 20,
    joining_date DATE NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    KEY idx_users_dept_id (dept_id),
    CONSTRAINT fk_users_department
        FOREIGN KEY (dept_id) REFERENCES department(id)
);

ALTER TABLE department
    ADD CONSTRAINT fk_department_manager
    FOREIGN KEY (manager_id) REFERENCES users(id);

CREATE TABLE leave_request (
    id BIGINT NOT NULL AUTO_INCREMENT,
    emp_id BIGINT NOT NULL,
    leave_type_id BIGINT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    total_days INT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at TIMESTAMP NULL,
    approved_by BIGINT NULL,
    rejection_reason VARCHAR(500) NULL,
    PRIMARY KEY (id),
    KEY idx_leave_request_emp_id (emp_id),
    KEY idx_leave_request_leave_type_id (leave_type_id),
    KEY idx_leave_request_approved_by (approved_by),
    KEY idx_leave_request_status (status),
    KEY idx_leave_request_start_date (start_date),
    KEY idx_leave_request_end_date (end_date),
    CONSTRAINT fk_leave_request_employee
        FOREIGN KEY (emp_id) REFERENCES users(id),
    CONSTRAINT fk_leave_request_leave_type
        FOREIGN KEY (leave_type_id) REFERENCES leave_types(id),
    CONSTRAINT fk_leave_request_approved_by
        FOREIGN KEY (approved_by) REFERENCES users(id)
);
