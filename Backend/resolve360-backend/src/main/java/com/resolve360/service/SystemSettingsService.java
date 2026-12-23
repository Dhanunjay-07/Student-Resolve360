package com.resolve360.service;

import com.resolve360.dto.SystemSettingsDTO;
import com.resolve360.model.SystemSettings;
import com.resolve360.repository.SystemSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class SystemSettingsService {

    private static final long SINGLETON_ID = 1L;

    private final SystemSettingsRepository repository;

    public SystemSettingsService(SystemSettingsRepository repository) {
        this.repository = repository;
    }

    public SystemSettingsDTO getSettings() {
        SystemSettings settings = repository.findById(SINGLETON_ID)
                .orElseGet(this::createDefaultSettings);
        return SystemSettingsDTO.from(settings);
    }

    @Transactional
    public SystemSettingsDTO updateSettings(SystemSettingsDTO dto) {
        SystemSettings settings = repository.findById(SINGLETON_ID)
                .orElseGet(this::createDefaultSettings);

        if (dto.getUniversityName() != null) {
            settings.setUniversityName(dto.getUniversityName().trim());
        }
        if (dto.getSupportEmail() != null) {
            settings.setSupportEmail(dto.getSupportEmail().trim());
        }
        if (dto.getDefaultSlaHours() != null && dto.getDefaultSlaHours() > 0) {
            settings.setDefaultSlaHours(dto.getDefaultSlaHours());
        }
        if (dto.getAutoNotifyStudents() != null) {
            settings.setAutoNotifyStudents(dto.getAutoNotifyStudents());
        }
        if (dto.getEscalateCriticalAutomatically() != null) {
            settings.setEscalateCriticalAutomatically(dto.getEscalateCriticalAutomatically());
        }
        if (dto.getMaintenanceBannerEnabled() != null) {
            settings.setMaintenanceBannerEnabled(dto.getMaintenanceBannerEnabled());
        }
        if (dto.getMaintenanceBannerText() != null) {
            settings.setMaintenanceBannerText(dto.getMaintenanceBannerText().trim());
        }
        if (dto.getNotifyOnNewTicket() != null) {
            settings.setNotifyOnNewTicket(dto.getNotifyOnNewTicket());
        }
        if (dto.getNotifyOnHighPriority() != null) {
            settings.setNotifyOnHighPriority(dto.getNotifyOnHighPriority());
        }
        if (dto.getNotifyOnUnassigned() != null) {
            settings.setNotifyOnUnassigned(dto.getNotifyOnUnassigned());
        }
        if (dto.getDailyDigestEnabled() != null) {
            settings.setDailyDigestEnabled(dto.getDailyDigestEnabled());
        }
        settings.setUpdatedAt(LocalDateTime.now());

        return SystemSettingsDTO.from(repository.save(settings));
    }

    private SystemSettings createDefaultSettings() {
        SystemSettings defaults = new SystemSettings();
        defaults.setId(SINGLETON_ID);
        return repository.save(defaults);
    }
}
