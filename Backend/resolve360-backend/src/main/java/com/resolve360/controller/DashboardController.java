package com.resolve360.controller;

import com.resolve360.dto.DashboardResponseDTO;
import com.resolve360.model.User;
import com.resolve360.security.CurrentUserService;
import com.resolve360.service.DashboardService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final CurrentUserService currentUserService;

    public DashboardController(
            DashboardService dashboardService,
            CurrentUserService currentUserService
    ) {
        this.dashboardService = dashboardService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/stats")
    public ResponseEntity<DashboardResponseDTO> getDashboardStats(Authentication authentication) {
        User viewer = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(dashboardService.getDashboardStats(viewer));
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<Map<String, Object>> getUserDashboard(
            Authentication authentication,
            @PathVariable Long userId
    ) {
        User user = currentUserService.requireCurrentUser(authentication);
        if (user.getRole() != User.Role.ADMIN && !user.getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return ResponseEntity.ok(dashboardService.getUserDashboard(userId));
    }
}
