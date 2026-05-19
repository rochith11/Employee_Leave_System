package com.example.employee_leave_system.repository;

import com.example.employee_leave_system.entity.LeaveRequest;
import com.example.employee_leave_system.enums.LeaveStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    Page<LeaveRequest> findByEmployeeIdOrderByAppliedAtDesc(Long employeeId, Pageable pageable);

    Page<LeaveRequest> findByStatusOrderByAppliedAtAsc(LeaveStatus status, Pageable pageable);

    @Query("""
            SELECT lr
            FROM LeaveRequest lr
            WHERE lr.employee.id = :employeeId
              AND lr.status IN :statuses
              AND lr.startDate <= :endDate
              AND lr.endDate >= :startDate
            """)
    List<LeaveRequest> findOverlappingRequests(
            @Param("employeeId") Long employeeId,
            @Param("statuses") Collection<LeaveStatus> statuses,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    long countByStatus(LeaveStatus status);

    @Query("""
            SELECT lr.status, COUNT(lr)
            FROM LeaveRequest lr
            GROUP BY lr.status
            """)
    List<Object[]> countGroupedByStatus();

    @Query("""
            SELECT lr.employee.department.deptName, COUNT(lr)
            FROM LeaveRequest lr
            GROUP BY lr.employee.department.deptName
            """)
    List<Object[]> countGroupedByDepartment();

    @Query("""
            SELECT lr.leaveType.typeName, COUNT(lr)
            FROM LeaveRequest lr
            GROUP BY lr.leaveType.typeName
            """)
    List<Object[]> countGroupedByLeaveType();
}
