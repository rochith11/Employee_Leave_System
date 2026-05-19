package com.example.employee_leave_system.service;

import com.example.employee_leave_system.dto.response.UserResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserService {

    Page<UserResponse> getEmployees(Pageable pageable);
}
