package com.example.employee_leave_system.controller;

import com.example.employee_leave_system.dto.request.LeaveApplyRequest;
import com.example.employee_leave_system.dto.request.RejectLeaveRequest;
import com.example.employee_leave_system.dto.response.LeaveAnalyticsResponse;
import com.example.employee_leave_system.dto.response.LeaveBalanceResponse;
import com.example.employee_leave_system.dto.response.LeaveResponse;
import com.example.employee_leave_system.dto.response.ErrorResponse;
import com.example.employee_leave_system.entity.User;
import com.example.employee_leave_system.exception.ResourceNotFoundException;
import com.example.employee_leave_system.repository.UserRepository;
import com.example.employee_leave_system.service.LeaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/leaves")
@Tag(name = "Leaves", description = "Leave management APIs")
public class LeaveController {

    private final LeaveService leaveService;
    private final UserRepository userRepository;

    public LeaveController(LeaveService leaveService, UserRepository userRepository) {
        this.leaveService = leaveService;
        this.userRepository = userRepository;
    }

    @PostMapping("/apply")
    @Operation(summary = "Apply for a leave", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Leave application created", content = @Content(schema = @Schema(implementation = LeaveResponse.class))),
            @ApiResponse(responseCode = "400", description = "Bad request", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public LeaveResponse applyLeave(@Valid @RequestBody LeaveApplyRequest request, Authentication authentication) {
        Long employeeId = getCurrentUserId(authentication);
        return leaveService.applyLeave(employeeId, request);
    }

    @GetMapping("/my-leaves")
    public Page<LeaveResponse> getMyLeaves(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {
        Long employeeId = getCurrentUserId(authentication);
        Pageable pageable = PageRequest.of(page, size);
        return leaveService.getEmployeeLeaves(employeeId, pageable);
    }

    @PutMapping("/{id}/cancel")
    public LeaveResponse cancelLeave(@PathVariable Long id, Authentication authentication) {
        Long employeeId = getCurrentUserId(authentication);
        return leaveService.cancelLeave(id, employeeId);
    }

    @GetMapping("/pending")
    public Page<LeaveResponse> getPendingLeaves(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return leaveService.getPendingLeaves(pageable);
    }

    @PutMapping("/{id}/approve")
    @Operation(summary = "Approve a leave request", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Leave approved", content = @Content(schema = @Schema(implementation = LeaveResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Not found", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - optimistic locking", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public LeaveResponse approveLeave(@Parameter(description = "Leave request id") @PathVariable Long id,
            Authentication authentication) {
        Long approverId = getCurrentUserId(authentication);
        return leaveService.approveLeave(id, approverId);
    }

    @PutMapping("/{id}/reject")
    @Operation(summary = "Reject a leave request", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Leave rejected", content = @Content(schema = @Schema(implementation = LeaveResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Not found", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - optimistic locking", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public LeaveResponse rejectLeave(
            @Parameter(description = "Leave request id") @PathVariable Long id,
            @Valid @RequestBody RejectLeaveRequest request,
            Authentication authentication) {
        Long approverId = getCurrentUserId(authentication);
        return leaveService.rejectLeave(id, approverId, request);
    }

    @GetMapping("/balance")
    public LeaveBalanceResponse getBalance(Authentication authentication) {
        Long employeeId = getCurrentUserId(authentication);
        return leaveService.getLeaveBalance(employeeId);
    }

    @GetMapping("/analytics")
    public LeaveAnalyticsResponse getAnalytics() {
        return leaveService.getAnalytics();
    }

    private Long getCurrentUserId(Authentication authentication) {
        String email = authentication.getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        return user.getId();
    }
}
