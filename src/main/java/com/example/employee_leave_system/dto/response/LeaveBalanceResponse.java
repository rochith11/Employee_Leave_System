package com.example.employee_leave_system.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class LeaveBalanceResponse {

    private Long userId;
    private Integer leaveBalance;
}
