package com.example.employee_leave_system.service;

import com.example.employee_leave_system.dto.request.LoginRequest;
import com.example.employee_leave_system.dto.request.RegisterRequest;
import com.example.employee_leave_system.dto.response.AuthResponse;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
