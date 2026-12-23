package com.resolve360.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "system_settings")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SystemSettings {

    @Id
    private Long id = 1L;

    private String universityName = "Northbridge University";

    private String supportEmail = "support@northbridge.edu";

    private Integer defaultSlaHours = 24;

    private Boolean autoNotifyStudents = true;

    private Boolean escalateCriticalAutomatically = true;

    private Boolean maintenanceBannerEnabled = false;

    @Column(columnDefinition = "TEXT")
    private String maintenanceBannerText = "Scheduled Registrar portal sync tonight 11:00 PM – 11:30 PM.";

    private Boolean notifyOnNewTicket = true;

    private Boolean notifyOnHighPriority = true;

    private Boolean notifyOnUnassigned = true;

    private Boolean dailyDigestEnabled = false;

    private LocalDateTime updatedAt = LocalDateTime.now();
}
