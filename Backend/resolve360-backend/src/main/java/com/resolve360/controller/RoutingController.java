package com.resolve360.controller;

import com.resolve360.dto.SupportRequestResponseDTO;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import com.resolve360.security.CurrentUserService;
import com.resolve360.service.RoutingService;
import com.resolve360.service.SupportRequestMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/routing/requests/{requestId}")
public class RoutingController {

    private final RoutingService routingService;
    private final SupportRequestMapper requestMapper;
    private final CurrentUserService currentUserService;

    public RoutingController(
            RoutingService routingService,
            SupportRequestMapper requestMapper,
            CurrentUserService currentUserService
    ) {
        this.routingService = routingService;
        this.requestMapper = requestMapper;
        this.currentUserService = currentUserService;
    }

    @PutMapping("/department")
    public ResponseEntity<SupportRequestResponseDTO> assignDepartment(
            Authentication authentication,
            @PathVariable Long requestId,
            @RequestBody AssignmentRequest request
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        SupportRequest updated = routingService.assignDepartment(requestId, request.departmentId());
        return ResponseEntity.ok(requestMapper.toDto(updated, actor));
    }

    @PutMapping("/staff")
    public ResponseEntity<SupportRequestResponseDTO> assignStaff(
            Authentication authentication,
            @PathVariable Long requestId,
            @RequestBody AssignmentRequest request
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        SupportRequest updated = routingService.assignStaff(requestId, request.staffId());
        return ResponseEntity.ok(requestMapper.toDto(updated, actor));
    }

    @PutMapping("/assign")
    public ResponseEntity<SupportRequestResponseDTO> assignDepartmentAndStaff(
            Authentication authentication,
            @PathVariable Long requestId,
            @RequestBody AssignmentRequest request
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(
                routingService.assignDepartmentAndStaff(
                        requestId,
                        request.departmentId(),
                        request.staffId(),
                        actor
                )
        );
    }

    @PostMapping("/auto-assign")
    public ResponseEntity<SupportRequestResponseDTO> autoAssign(
            Authentication authentication,
            @PathVariable Long requestId
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        SupportRequest updated = routingService.autoAssign(requestId);
        return ResponseEntity.ok(requestMapper.toDto(updated, actor));
    }

    public record AssignmentRequest(Long departmentId, Long staffId) {
    }
}
