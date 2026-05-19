package com.example.employee_leave_system.service.impl;

import com.example.employee_leave_system.dto.request.LeaveApplyRequest;
import com.example.employee_leave_system.dto.request.RejectLeaveRequest;
import com.example.employee_leave_system.dto.response.LeaveAnalyticsResponse;
import com.example.employee_leave_system.dto.response.LeaveBalanceResponse;
import com.example.employee_leave_system.dto.response.LeaveResponse;
import com.example.employee_leave_system.entity.LeaveRequest;
import com.example.employee_leave_system.entity.LeaveType;
import com.example.employee_leave_system.entity.User;
import com.example.employee_leave_system.enums.LeaveStatus;
import com.example.employee_leave_system.exception.BadRequestException;
import com.example.employee_leave_system.exception.ResourceNotFoundException;
import com.example.employee_leave_system.repository.LeaveRequestRepository;
import com.example.employee_leave_system.repository.LeaveTypeRepository;
import com.example.employee_leave_system.repository.UserRepository;
import com.example.employee_leave_system.service.LeaveService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class LeaveServiceImpl implements LeaveService {

    private static final Set<LeaveStatus> ACTIVE_STATUSES = EnumSet.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveRequestRepository leaveRequestRepository;
    private final UserRepository userRepository;
    private final LeaveTypeRepository leaveTypeRepository;

    public LeaveServiceImpl(
            LeaveRequestRepository leaveRequestRepository,
            UserRepository userRepository,
            LeaveTypeRepository leaveTypeRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.userRepository = userRepository;
        this.leaveTypeRepository = leaveTypeRepository;
    }

    @Override
    public LeaveResponse applyLeave(Long employeeId, LeaveApplyRequest request) {
        User employee = findUser(employeeId);
        LeaveType leaveType = leaveTypeRepository.findById(request.getLeaveTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));

        validateDateRange(request.getStartDate(), request.getEndDate());

        int totalDays = calculateDays(request.getStartDate(), request.getEndDate());
        if (totalDays > employee.getLeaveBalance()) {
            throw new BadRequestException("Insufficient leave balance");
        }

        List<LeaveRequest> overlaps = leaveRequestRepository.findOverlappingRequests(
                employeeId,
                ACTIVE_STATUSES,
                request.getStartDate(),
                request.getEndDate());
        if (!overlaps.isEmpty()) {
            throw new BadRequestException("Overlapping leave request exists");
        }

        if (totalDays > leaveType.getMaxDaysPerYear()) {
            throw new BadRequestException("Requested days exceed leave type annual maximum");
        }

        LeaveRequest leaveRequest = new LeaveRequest();
        leaveRequest.setEmployee(employee);
        leaveRequest.setLeaveType(leaveType);
        leaveRequest.setStartDate(request.getStartDate());
        leaveRequest.setEndDate(request.getEndDate());
        leaveRequest.setTotalDays(totalDays);
        leaveRequest.setReason(request.getReason());
        leaveRequest.setStatus(LeaveStatus.PENDING);

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);
        return toResponse(saved);
    }

    @Override
    public LeaveResponse cancelLeave(Long leaveId, Long employeeId) {
        LeaveRequest leaveRequest = findLeaveRequest(leaveId);
        if (!leaveRequest.getEmployee().getId().equals(employeeId)) {
            throw new BadRequestException("You can only cancel your own leave request");
        }
        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw new BadRequestException("Only pending leave requests can be cancelled");
        }

        leaveRequest.setStatus(LeaveStatus.CANCELLED);
        leaveRequest.setApprovedAt(null);
        leaveRequest.setApprovedBy(null);
        leaveRequest.setRejectionReason(null);
        return toResponse(leaveRequestRepository.save(leaveRequest));
    }

    @Override
    public LeaveResponse approveLeave(Long leaveId, Long approverId) {
        LeaveRequest leaveRequest = findLeaveRequest(leaveId);
        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw new BadRequestException("Only pending leave requests can be approved");
        }

        User approver = findUser(approverId);
        User employee = leaveRequest.getEmployee();

        int newBalance = employee.getLeaveBalance() - leaveRequest.getTotalDays();
        if (newBalance < 0) {
            throw new BadRequestException("Insufficient leave balance to approve this request");
        }

        employee.setLeaveBalance(newBalance);
        userRepository.save(employee);

        leaveRequest.setStatus(LeaveStatus.APPROVED);
        leaveRequest.setApprovedAt(LocalDateTime.now());
        leaveRequest.setApprovedBy(approver);
        leaveRequest.setRejectionReason(null);

        return toResponse(leaveRequestRepository.save(leaveRequest));
    }

    @Override
    public LeaveResponse rejectLeave(Long leaveId, Long approverId, RejectLeaveRequest request) {
        LeaveRequest leaveRequest = findLeaveRequest(leaveId);
        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw new BadRequestException("Only pending leave requests can be rejected");
        }

        User approver = findUser(approverId);

        leaveRequest.setStatus(LeaveStatus.REJECTED);
        leaveRequest.setApprovedAt(LocalDateTime.now());
        leaveRequest.setApprovedBy(approver);
        leaveRequest.setRejectionReason(request.getRejectionReason());

        return toResponse(leaveRequestRepository.save(leaveRequest));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeaveResponse> getEmployeeLeaves(Long employeeId, Pageable pageable) {
        return leaveRequestRepository.findByEmployeeIdOrderByAppliedAtDesc(employeeId, pageable)
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeaveResponse> getPendingLeaves(Pageable pageable) {
        return leaveRequestRepository.findByStatusOrderByAppliedAtAsc(LeaveStatus.PENDING, pageable)
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveBalanceResponse getLeaveBalance(Long employeeId) {
        User user = findUser(employeeId);
        return LeaveBalanceResponse.builder()
                .userId(user.getId())
                .leaveBalance(user.getLeaveBalance())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveAnalyticsResponse getAnalytics() {
        Map<String, Long> byStatus = toCountMap(leaveRequestRepository.countGroupedByStatus());
        Map<String, Long> byDepartment = toCountMap(leaveRequestRepository.countGroupedByDepartment());
        Map<String, Long> byLeaveType = toCountMap(leaveRequestRepository.countGroupedByLeaveType());

        return LeaveAnalyticsResponse.builder()
                .byStatus(byStatus)
                .byDepartment(byDepartment)
                .byLeaveType(byLeaveType)
                .build();
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private LeaveRequest findLeaveRequest(Long leaveId) {
        return leaveRequestRepository.findById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found"));
    }

    private int calculateDays(LocalDate startDate, LocalDate endDate) {
        return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("End date must be after or equal to start date");
        }
    }

    private LeaveResponse toResponse(LeaveRequest leaveRequest) {
        String employeeName = leaveRequest.getEmployee().getFirstName() + " "
                + leaveRequest.getEmployee().getLastName();
        Long approvedById = leaveRequest.getApprovedBy() != null ? leaveRequest.getApprovedBy().getId() : null;

        return LeaveResponse.builder()
                .id(leaveRequest.getId())
                .employeeId(leaveRequest.getEmployee().getId())
                .employeeName(employeeName)
                .leaveType(leaveRequest.getLeaveType().getTypeName())
                .startDate(leaveRequest.getStartDate())
                .endDate(leaveRequest.getEndDate())
                .totalDays(leaveRequest.getTotalDays())
                .reason(leaveRequest.getReason())
                .status(leaveRequest.getStatus())
                .appliedAt(leaveRequest.getAppliedAt())
                .approvedAt(leaveRequest.getApprovedAt())
                .approvedBy(approvedById)
                .rejectionReason(leaveRequest.getRejectionReason())
                .build();
    }

    private Map<String, Long> toCountMap(List<Object[]> rows) {
        Map<String, Long> result = new LinkedHashMap<>();
        for (Object[] row : rows) {
            if (row.length < 2) {
                continue;
            }

            String key = String.valueOf(row[0]);
            Long count = extractLong(row[1]);
            result.put(key, count);
        }
        return result;
    }

    private Long extractLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }
}
