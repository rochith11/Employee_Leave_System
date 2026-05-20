-- Seed an initial admin user for CI and first-run
-- Password: Admin@123
-- BCrypt hash for 'Admin@123' (cost 12)
-- NOTE: change the password/hash in CI if you want a different secret

INSERT INTO department (dept_name, created_at)
SELECT 'Administration', CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM department WHERE dept_name = 'Administration');

INSERT INTO users (first_name, last_name, email, password, phone_no, dept_id, role, leave_balance, joining_date, is_active, created_at, updated_at)
SELECT 'System', 'Admin', 'admin@example.com', '$2a$12$KIXQ1gQyZQmZ6h1u7YqCye7Yw0uFzG8y9F1vH0pF9q6vZr8Yp1b1W', '', d.id, 'ADMIN', 999, CURRENT_DATE, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM department d
WHERE d.dept_name = 'Administration'
  AND NOT EXISTS (SELECT 1 FROM users u WHERE u.email = 'admin@example.com');
