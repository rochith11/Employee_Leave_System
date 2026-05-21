package com.example.employee_leave_system.integration;

import com.example.employee_leave_system.test.TestcontainersMySQLConfig;

import com.example.employee_leave_system.entity.Department;
import com.example.employee_leave_system.entity.User;
import com.example.employee_leave_system.enums.Role;
import com.example.employee_leave_system.repository.DepartmentRepository;
import com.example.employee_leave_system.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class AuthIntegrationTest extends TestcontainersMySQLConfig {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private com.example.employee_leave_system.repository.LeaveRequestRepository leaveRequestRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        leaveRequestRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();

        Department dept = new Department();
        dept.setDeptName("IT");
        Department savedDept = departmentRepository.save(dept);

        User u = new User();
        u.setFirstName("Test");
        u.setLastName("User");
        u.setEmail("user@example.com");
        u.setPassword(passwordEncoder.encode("password"));
        u.setJoiningDate(LocalDate.now());
        u.setDepartment(savedDept);
        u.setRole(Role.EMPLOYEE);
        u.setIsActive(true);
        userRepository.save(u);
    }

    @Test
    void loginReturnsJwtToken() throws Exception {
        var payload = objectMapper.writeValueAsString(
                new java.util.HashMap<String, String>() {
                    {
                        put("email", "user@example.com");
                        put("password", "password");
                    }
                });

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void protectedEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/leaves/my-leaves"))
                .andExpect(status().isForbidden());
    }
}
