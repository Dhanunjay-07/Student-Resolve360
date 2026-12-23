package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserDashboardResponseDTO {

    private List<NotificationResponseDTO> notifications;
    private long totalNotifications;
    private long unreadNotifications;
}
