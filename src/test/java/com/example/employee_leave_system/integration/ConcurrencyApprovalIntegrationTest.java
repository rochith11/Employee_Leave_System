package com.example.employee_leave_system.integration;

import com.example.employee_leave_system.test.TestcontainersMySQLConfig;

import com.example.employee_leave_system.dto.request.LeaveApplyRequest;
import com.example.employee_leave_system.entity.Department;
import com.example.employee_leave_system.entity.LeaveType;
import com.example.employee_leave_system.entity.User;
import com.example.employee_leave_system.enums.LeaveStatus;
import com.example.employee_leave_system.enums.Role;
import com.example.employee_leave_system.repository.DepartmentRepository;
import com.example.employee_leave_system.repository.LeaveRequestRepository;
import com.example.employee_leave_system.repository.LeaveTypeRepository;
import com.example.employee_leave_system.repository.UserRepository;
import com.example.employee_leave_system.service.LeaveService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
public class ConcurrencyApprovalIntegrationTest extends TestcontainersMySQLConfig {

    @Autowired
    private LeaveService leaveService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private LeaveTypeRepository leaveTypeRepository;

    @Autowired
    private LeaveRequestRepository leaveRequestRepository;

    private User employee;
    private User mgr1;
    private User mgr2;
    private LeaveType annual;

    @BeforeEach
    void setUp() {
        leaveRequestRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();
        leaveTypeRepository.deleteAll();

        Department dept = new Department();
        dept.setDeptName("Ops");
        dept = departmentRepository.save(dept);

        annual = new LeaveType();
        annual.setTypeName("ANNUAL_" + System.currentTimeMillis());
        annual.setMaxDaysPerYear(30);
        annual = leaveTypeRepository.save(annual);

        employee = new User();
        employee.setFirstName("Conc");
        employee.setLastName("User");
        employee.setEmail("conc-emp@example.com");
        employee.setPassword("pwd");
        employee.setJoiningDate(LocalDate.now());
        employee.setDepartment(dept);
        employee.setRole(Role.EMPLOYEE);
        employee.setLeaveBalance(10);
        employee.setIsActive(true);
        employee = userRepository.save(employee);

        mgr1 = new User();
        mgr1.setFirstName("Mgr1");
        mgr1.setLastName("One");
        mgr1.setEmail("mgr1-conc@example.com");
        mgr1.setPassword("pwd");
        mgr1.setJoiningDate(LocalDate.now());
        mgr1.setDepartment(dept);
        mgr1.setRole(Role.MANAGER);
        mgr1.setLeaveBalance(20);
        mgr1.setIsActive(true);
        mgr1 = userRepository.save(mgr1);

        mgr2 = new User();
        mgr2.setFirstName("Mgr2");
        mgr2.setLastName("Two");
        mgr2.setEmail("mgr2-conc@example.com");
        mgr2.setPassword("pwd");
        mgr2.setJoiningDate(LocalDate.now());
        mgr2.setDepartment(dept);
        mgr2.setRole(Role.MANAGER);
        mgr2.setLeaveBalance(20);
        mgr2.setIsActive(true);
        mgr2 = userRepository.save(mgr2);
    }

    @Test
    void concurrentApprovals_onlyOneApplies() throws InterruptedException, ExecutionException {
        LeaveApplyRequest req = new LeaveApplyRequest();
        req.setLeaveTypeId(annual.getId());
        req.setStartDate(LocalDate.now().plusDays(1));
        req.setEndDate(LocalDate.now().plusDays(2));
        req.setReason("Concurrent test");

        var applied = leaveService.applyLeave(employee.getId(), req);

        ExecutorService ex = Executors.newFixedThreadPool(2);
        List<Callable<Boolean>> tasks = new ArrayList<>();
        tasks.add(() -> {
            try {
                leaveService.approveLeave(applied.getId(), mgr1.getId());
                return true;
            } catch (Exception e) {
                return false;
            }
        });
        tasks.add(() -> {
            try {
                leaveService.approveLeave(applied.getId(), mgr2.getId());
                return true;
            } catch (Exception e) {
                return false;
            }
        });

        List<Future<Boolean>> results = ex.invokeAll(tasks);
        int successCount = 0;
        for (Future<Boolean> f : results) {
            if (f.get())
                successCount++;
        }

        assertThat(successCount).isEqualTo(1);

        var emp = userRepository.findById(employee.getId()).orElseThrow();
        // leave was 2 days
        assertThat(emp.getLeaveBalance()).isEqualTo(8);
        ex.shutdownNow();
    }
}
