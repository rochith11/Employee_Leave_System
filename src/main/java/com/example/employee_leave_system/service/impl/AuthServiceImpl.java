package com.example.employee_leave_system.service.impl;

import com.example.employee_leave_system.dto.request.LoginRequest;
import com.example.employee_leave_system.dto.request.RegisterRequest;
import com.example.employee_leave_system.dto.response.AuthResponse;
import com.example.employee_leave_system.entity.Department;
import com.example.employee_leave_system.entity.User;
import com.example.employee_leave_system.exception.ConflictException;
import com.example.employee_leave_system.exception.ResourceNotFoundException;
import com.example.employee_leave_system.exception.UnauthorizedException;
import com.example.employee_leave_system.repository.DepartmentRepository;
import com.example.employee_leave_system.repository.UserRepository;
import com.example.employee_leave_system.security.JwtService;
import com.example.employee_leave_system.service.AuthService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthServiceImpl(
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Override
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Email is already registered");
        }

        Department department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        User user = new User();
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhoneNo(request.getPhoneNo());
        user.setDepartment(department);
        user.setRole(request.getRole());
        user.setJoiningDate(request.getJoiningDate());
        user.setLeaveBalance(20);
        user.setIsActive(true);

        User savedUser = userRepository.save(user);
        return toAuthResponse(savedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials"));

        if (Boolean.FALSE.equals(user.getIsActive())) {
            throw new UnauthorizedException("User account is inactive");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new UnauthorizedException("Invalid credentials");
        }

        return toAuthResponse(user);
    }

    private AuthResponse toAuthResponse(User user) {
        String token = jwtService.generateToken(user.getEmail());

        return AuthResponse.builder()
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .role(user.getRole())
                .token(token)
                .build();
    }
}
