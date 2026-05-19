package com.example.employee_leave_system.service.impl;

import com.example.employee_leave_system.dto.response.UserResponse;
import com.example.employee_leave_system.entity.User;
import com.example.employee_leave_system.repository.UserRepository;
import com.example.employee_leave_system.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    public UserServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public Page<UserResponse> getEmployees(Pageable pageable) {
        return userRepository.findAll(pageable)
                .map(this::toUserResponse);
    }

    private UserResponse toUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .phoneNo(user.getPhoneNo())
                .departmentName(user.getDepartment().getDeptName())
                .role(user.getRole())
                .leaveBalance(user.getLeaveBalance())
                .active(user.getIsActive())
                .build();
    }
}
