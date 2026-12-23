package com.resolve360.controller;

import com.resolve360.dto.SystemSettingsDTO;
import com.resolve360.service.SystemSettingsService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/settings")
public class SystemSettingsController {

    private final SystemSettingsService settingsService;

    public SystemSettingsController(SystemSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public ResponseEntity<SystemSettingsDTO> getSettings() {
        return ResponseEntity.ok(settingsService.getSettings());
    }

    @GetMapping("/public")
    @SecurityRequirements
    public ResponseEntity<Map<String, Object>> getPublicSettings() {
        SystemSettingsDTO settings = settingsService.getSettings();
        return ResponseEntity.ok(Map.of(
                "universityName", settings.getUniversityName(),
                "supportEmail", settings.getSupportEmail(),
                "maintenanceBannerEnabled", Boolean.TRUE.equals(settings.getMaintenanceBannerEnabled()),
                "maintenanceBannerText", settings.getMaintenanceBannerText() != null ? settings.getMaintenanceBannerText() : ""
        ));
    }

    @PutMapping
    public ResponseEntity<SystemSettingsDTO> updateSettings(@RequestBody SystemSettingsDTO dto) {
        return ResponseEntity.ok(settingsService.updateSettings(dto));
    }
}
