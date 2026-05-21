package com.example.employee_leave_system.integration;

import com.example.employee_leave_system.test.TestcontainersMySQLConfig;

import com.example.employee_leave_system.dto.request.LeaveApplyRequest;
import com.example.employee_leave_system.entity.Department;
import com.example.employee_leave_system.entity.User;
import com.example.employee_leave_system.entity.LeaveType;
import com.example.employee_leave_system.repository.DepartmentRepository;
import com.example.employee_leave_system.repository.LeaveTypeRepository;
import com.example.employee_leave_system.repository.UserRepository;
import com.example.employee_leave_system.repository.LeaveRequestRepository;
import com.example.employee_leave_system.service.LeaveService;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class ConcurrencyApprovalControllerTest extends TestcontainersMySQLConfig {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private LeaveTypeRepository leaveTypeRepository;

    @Autowired
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired
    private LeaveService leaveService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private com.example.employee_leave_system.entity.User employee;
    private com.example.employee_leave_system.entity.User mgr1;
    private com.example.employee_leave_system.entity.User mgr2;
    private LeaveType annual;

    @BeforeEach
    void setUp() throws Exception {
        leaveRequestRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();
        leaveTypeRepository.deleteAll();

        Department dept = new Department();
        dept.setDeptName("OpsCtrl");
        dept = departmentRepository.save(dept);

        annual = new LeaveType();
        annual.setTypeName("ANNUAL_CTRL_" + System.currentTimeMillis());
        annual.setMaxDaysPerYear(30);
        annual = leaveTypeRepository.save(annual);

        employee = new com.example.employee_leave_system.entity.User();
        employee.setFirstName("Ctrl");
        employee.setLastName("Emp");
        employee.setEmail("ctrl-emp@example.com");
        employee.setPassword(passwordEncoder.encode("password"));
        employee.setJoiningDate(LocalDate.now());
        employee.setDepartment(dept);
        employee.setRole(com.example.employee_leave_system.enums.Role.EMPLOYEE);
        employee.setLeaveBalance(10);
        employee.setIsActive(true);
        employee = userRepository.save(employee);

        mgr1 = new com.example.employee_leave_system.entity.User();
        mgr1.setFirstName("CtrlMgr1");
        mgr1.setLastName("A");
        mgr1.setEmail("ctrl-mgr1@example.com");
        mgr1.setPassword(passwordEncoder.encode("password"));
        mgr1.setJoiningDate(LocalDate.now());
        mgr1.setDepartment(dept);
        mgr1.setRole(com.example.employee_leave_system.enums.Role.MANAGER);
        mgr1.setIsActive(true);
        mgr1 = userRepository.save(mgr1);

        mgr2 = new com.example.employee_leave_system.entity.User();
        mgr2.setFirstName("CtrlMgr2");
        mgr2.setLastName("B");
        mgr2.setEmail("ctrl-mgr2@example.com");
        mgr2.setPassword(passwordEncoder.encode("password"));
        mgr2.setJoiningDate(LocalDate.now());
        mgr2.setDepartment(dept);
        mgr2.setRole(com.example.employee_leave_system.enums.Role.MANAGER);
        mgr2.setIsActive(true);
        mgr2 = userRepository.save(mgr2);

        // apply leave via service
        LeaveApplyRequest req = new LeaveApplyRequest();
        req.setLeaveTypeId(annual.getId());
        req.setStartDate(LocalDate.now().plusDays(1));
        req.setEndDate(LocalDate.now().plusDays(2));
        req.setReason("Controller concurrent");
        leaveService.applyLeave(employee.getId(), req);
    }

    @Test
    void controllerConcurrentApprovals_returnsOne409AndOne200() throws Exception {
        // login both managers
        String payload1 = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {
            {
                put("email", "ctrl-mgr1@example.com");
                put("password", "password");
            }
        });
        var res1 = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(payload1))
                .andExpect(status().isOk()).andReturn();
        String token1 = objectMapper.readTree(res1.getResponse().getContentAsString()).get("token").asText();

        String payload2 = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {
            {
                put("email", "ctrl-mgr2@example.com");
                put("password", "password");
            }
        });
        var res2 = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(payload2))
                .andExpect(status().isOk()).andReturn();
        String token2 = objectMapper.readTree(res2.getResponse().getContentAsString()).get("token").asText();

        var leave = leaveRequestRepository.findAll().get(0);

        ExecutorService ex = Executors.newFixedThreadPool(2);
        List<Callable<Integer>> tasks = new ArrayList<>();
        tasks.add(() -> mockMvc
                .perform(put("/api/leaves/" + leave.getId() + "/approve").header("Authorization", "Bearer " + token1))
                .andReturn().getResponse().getStatus());
        tasks.add(() -> mockMvc
                .perform(put("/api/leaves/" + leave.getId() + "/approve").header("Authorization", "Bearer " + token2))
                .andReturn().getResponse().getStatus());

        List<Future<Integer>> results = ex.invokeAll(tasks);
        int ok = 0, conflict = 0;
        for (Future<Integer> f : results) {
            int status = f.get();
            if (status == 200)
                ok++;
            else if (status == 409)
                conflict++;
        }

        assertThat(ok).isEqualTo(1);
        assertThat(conflict).isEqualTo(1);

        ex.shutdownNow();
    }
}
