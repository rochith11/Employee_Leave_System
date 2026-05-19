package com.example.employee_leave_system.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RejectLeaveRequest {

    @NotBlank
    @Size(max = 500)
    private String rejectionReason;
}
