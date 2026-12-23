package com.resolve360.controller;

import com.resolve360.dto.AnalyticsOverviewDTO;
import com.resolve360.model.User;
import com.resolve360.security.CurrentUserService;
import com.resolve360.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final CurrentUserService currentUserService;

    public AnalyticsController(
            AnalyticsService analyticsService,
            CurrentUserService currentUserService
    ) {
        this.analyticsService = analyticsService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/overview")
    public ResponseEntity<AnalyticsOverviewDTO> getOverview(
            Authentication authentication,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Boolean unassigned
    ) {
        User viewer = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(analyticsService.getOverview(viewer, departmentId, unassigned));
    }
}
