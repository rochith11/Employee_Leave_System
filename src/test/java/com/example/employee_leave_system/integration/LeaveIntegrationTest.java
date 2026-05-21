package com.example.employee_leave_system.integration;

import com.example.employee_leave_system.test.TestcontainersMySQLConfig;

import com.example.employee_leave_system.entity.Department;
import com.example.employee_leave_system.entity.User;
import com.example.employee_leave_system.enums.Role;
import com.example.employee_leave_system.repository.DepartmentRepository;
import com.example.employee_leave_system.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class LeaveIntegrationTest extends TestcontainersMySQLConfig {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private com.example.employee_leave_system.repository.LeaveRequestRepository leaveRequestRepository;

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

        User emp = new User();
        emp.setFirstName("Emp");
        emp.setLastName("One");
        emp.setEmail("emp1@example.com");
        emp.setPassword(passwordEncoder.encode("password"));
        emp.setJoiningDate(LocalDate.now());
        emp.setDepartment(savedDept);
        emp.setRole(Role.EMPLOYEE);
        emp.setIsActive(true);
        userRepository.save(emp);

        User mgr = new User();
        mgr.setFirstName("Mgr");
        mgr.setLastName("One");
        mgr.setEmail("mgr1@example.com");
        mgr.setPassword(passwordEncoder.encode("password"));
        mgr.setJoiningDate(LocalDate.now());
        mgr.setDepartment(savedDept);
        mgr.setRole(Role.MANAGER);
        mgr.setIsActive(true);
        userRepository.save(mgr);
    }

    @Test
    void managerCanViewPendingLeaves_but_employeeCannot() throws Exception {
        // login as employee
        String empLogin = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {
            {
                put("email", "emp1@example.com");
                put("password", "password");
            }
        });
        var empRes = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(empLogin))
                .andExpect(status().isOk()).andReturn();

        JsonNode empJson = objectMapper.readTree(empRes.getResponse().getContentAsString());
        String empToken = empJson.get("token").asText();

        // employee should be forbidden from viewing pending
        mockMvc.perform(get("/api/leaves/pending").header("Authorization", "Bearer " + empToken))
                .andExpect(status().isForbidden());

        // login as manager
        String mgrLogin = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {
            {
                put("email", "mgr1@example.com");
                put("password", "password");
            }
        });
        var mgrRes = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(mgrLogin))
                .andExpect(status().isOk()).andReturn();

        JsonNode mgrJson = objectMapper.readTree(mgrRes.getResponse().getContentAsString());
        String mgrToken = mgrJson.get("token").asText();

        // manager can view pending
        mockMvc.perform(get("/api/leaves/pending").header("Authorization", "Bearer " + mgrToken))
                .andExpect(status().isOk());
    }
}
