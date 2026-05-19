package com.example.employee_leave_system.repository;

import com.example.employee_leave_system.entity.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LeaveTypeRepository extends JpaRepository<LeaveType, Long> {

    Optional<LeaveType> findByTypeName(String typeName);
}
