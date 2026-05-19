package com.example.employee_leave_system.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.Map;

@Getter
@Builder
public class LeaveAnalyticsResponse {

    private Map<String, Long> byStatus;
    private Map<String, Long> byDepartment;
    private Map<String, Long> byLeaveType;
}
