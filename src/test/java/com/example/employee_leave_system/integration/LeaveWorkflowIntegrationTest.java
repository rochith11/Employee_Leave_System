package com.example.employee_leave_system.integration;

import com.example.employee_leave_system.test.TestcontainersMySQLConfig;

import com.example.employee_leave_system.dto.request.LeaveApplyRequest;
import com.example.employee_leave_system.dto.request.RejectLeaveRequest;
import com.example.employee_leave_system.entity.Department;
import com.example.employee_leave_system.entity.LeaveRequest;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
public class LeaveWorkflowIntegrationTest extends TestcontainersMySQLConfig {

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
    private User manager;
    private LeaveType annual;

    @BeforeEach
    void setUp() {
        leaveRequestRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();
        leaveTypeRepository.deleteAll();

        Department dept = new Department();
        dept.setDeptName("HR");
        dept = departmentRepository.save(dept);

        annual = new LeaveType();
        annual.setTypeName("ANNUAL_" + System.currentTimeMillis());
        annual.setMaxDaysPerYear(30);
        annual = leaveTypeRepository.save(annual);

        employee = new User();
        employee.setFirstName("Emp");
        employee.setLastName("Test");
        employee.setEmail("emp-wf@example.com");
        employee.setPassword("pwd");
        employee.setJoiningDate(LocalDate.now());
        employee.setDepartment(dept);
        employee.setRole(Role.EMPLOYEE);
        employee.setLeaveBalance(15);
        employee.setIsActive(true);
        employee = userRepository.save(employee);

        manager = new User();
        manager.setFirstName("Mgr");
        manager.setLastName("Test");
        manager.setEmail("mgr-wf@example.com");
        manager.setPassword("pwd");
        manager.setJoiningDate(LocalDate.now());
        manager.setDepartment(dept);
        manager.setRole(Role.MANAGER);
        manager.setLeaveBalance(20);
        manager.setIsActive(true);
        manager = userRepository.save(manager);
    }

    @Test
    void applyAndApproveFlow() {
        LeaveApplyRequest req = new LeaveApplyRequest();
        req.setLeaveTypeId(annual.getId());
        req.setStartDate(LocalDate.now().plusDays(1));
        req.setEndDate(LocalDate.now().plusDays(3));
        req.setReason("Vacation");

        var resp = leaveService.applyLeave(employee.getId(), req);
        assertThat(resp.getStatus()).isEqualTo(LeaveStatus.PENDING);

        var pending = leaveRequestRepository.findById(resp.getId()).orElseThrow();
        assertThat(pending.getTotalDays()).isEqualTo(3);

        var approved = leaveService.approveLeave(resp.getId(), manager.getId());
        assertThat(approved.getStatus()).isEqualTo(LeaveStatus.APPROVED);

        var emp = userRepository.findById(employee.getId()).orElseThrow();
        assertThat(emp.getLeaveBalance()).isEqualTo(12); // 15 - 3
    }

    @Test
    void applyAndRejectFlow() {
        LeaveApplyRequest req = new LeaveApplyRequest();
        req.setLeaveTypeId(annual.getId());
        req.setStartDate(LocalDate.now().plusDays(5));
        req.setEndDate(LocalDate.now().plusDays(6));
        req.setReason("Personal");

        var resp = leaveService.applyLeave(employee.getId(), req);
        assertThat(resp.getStatus()).isEqualTo(LeaveStatus.PENDING);

        RejectLeaveRequest r = new RejectLeaveRequest();
        r.setRejectionReason("Not allowed now");

        var rejected = leaveService.rejectLeave(resp.getId(), manager.getId(), r);
        assertThat(rejected.getStatus()).isEqualTo(LeaveStatus.REJECTED);
        assertThat(rejected.getRejectionReason()).isEqualTo("Not allowed now");
    }

    @Test
    void applyAndCancelFlow() {
        LeaveApplyRequest req = new LeaveApplyRequest();
        req.setLeaveTypeId(annual.getId());
        req.setStartDate(LocalDate.now().plusDays(10));
        req.setEndDate(LocalDate.now().plusDays(10));
        req.setReason("One day");

        var resp = leaveService.applyLeave(employee.getId(), req);
        assertThat(resp.getStatus()).isEqualTo(LeaveStatus.PENDING);

        var cancelled = leaveService.cancelLeave(resp.getId(), employee.getId());
        assertThat(cancelled.getStatus()).isEqualTo(LeaveStatus.CANCELLED);
    }
}
