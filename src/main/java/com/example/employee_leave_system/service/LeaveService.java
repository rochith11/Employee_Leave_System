package com.example.employee_leave_system.service;

import com.example.employee_leave_system.dto.request.LeaveApplyRequest;
import com.example.employee_leave_system.dto.request.RejectLeaveRequest;
import com.example.employee_leave_system.dto.response.LeaveAnalyticsResponse;
import com.example.employee_leave_system.dto.response.LeaveBalanceResponse;
import com.example.employee_leave_system.dto.response.LeaveResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface LeaveService {

    LeaveResponse applyLeave(Long employeeId, LeaveApplyRequest request);

    LeaveResponse cancelLeave(Long leaveId, Long employeeId);

    LeaveResponse approveLeave(Long leaveId, Long approverId);

    LeaveResponse rejectLeave(Long leaveId, Long approverId, RejectLeaveRequest request);

    Page<LeaveResponse> getEmployeeLeaves(Long employeeId, Pageable pageable);

    Page<LeaveResponse> getPendingLeaves(Pageable pageable);

    LeaveBalanceResponse getLeaveBalance(Long employeeId);

    LeaveAnalyticsResponse getAnalytics();
}
