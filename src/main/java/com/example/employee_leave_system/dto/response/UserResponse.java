package com.example.employee_leave_system.dto.response;

import com.example.employee_leave_system.enums.Role;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UserResponse {

    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNo;
    private String departmentName;
    private Role role;
    private Integer leaveBalance;
    private Boolean active;
}
