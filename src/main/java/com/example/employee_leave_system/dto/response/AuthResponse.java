package com.example.employee_leave_system.dto.response;

import com.example.employee_leave_system.enums.Role;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AuthResponse {

    private Long userId;
    private String firstName;
    private String lastName;
    private String email;
    private Role role;
    private String token;
}
