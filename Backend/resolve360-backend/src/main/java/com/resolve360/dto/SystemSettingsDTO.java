package com.resolve360.dto;

import com.resolve360.model.SystemSettings;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SystemSettingsDTO {

    private String universityName;
    private String supportEmail;
    private Integer defaultSlaHours;
    private Boolean autoNotifyStudents;
    private Boolean escalateCriticalAutomatically;
    private Boolean maintenanceBannerEnabled;
    private String maintenanceBannerText;
    private Boolean notifyOnNewTicket;
    private Boolean notifyOnHighPriority;
    private Boolean notifyOnUnassigned;
    private Boolean dailyDigestEnabled;
    private LocalDateTime updatedAt;

    public static SystemSettingsDTO from(SystemSettings s) {
        return new SystemSettingsDTO(
                s.getUniversityName(),
                s.getSupportEmail(),
                s.getDefaultSlaHours(),
                s.getAutoNotifyStudents(),
                s.getEscalateCriticalAutomatically(),
                s.getMaintenanceBannerEnabled(),
                s.getMaintenanceBannerText(),
                s.getNotifyOnNewTicket(),
                s.getNotifyOnHighPriority(),
                s.getNotifyOnUnassigned(),
                s.getDailyDigestEnabled(),
                s.getUpdatedAt()
        );
    }
}
