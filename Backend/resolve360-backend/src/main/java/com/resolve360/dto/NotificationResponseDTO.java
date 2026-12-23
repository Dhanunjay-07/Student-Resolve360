package com.resolve360.dto;

import com.resolve360.model.Notification;
import com.resolve360.model.User;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponseDTO {

    private Long id;
    private Long userId;
    private Long recipientUserId;
    private User.Role recipientRole;
    private Long requestId;
    private String ticketCode;
    private String title;
    private String message;
    private Notification.NotificationType type;
    private Boolean isRead;
    private Boolean read;
    private LocalDateTime createdAt;

    public static NotificationResponseDTO from(Notification n) {
        Long uid = n.getUser() != null ? n.getUser().getId() : null;
        User.Role role = n.getUser() != null ? n.getUser().getRole() : null;
        Long reqId = n.getSupportRequest() != null ? n.getSupportRequest().getId() : null;
        String code = n.getSupportRequest() != null ? n.getSupportRequest().getTicketCode() : null;
        boolean readFlag = Boolean.TRUE.equals(n.getIsRead());

        return new NotificationResponseDTO(
                n.getId(),
                uid,
                uid,
                role,
                reqId,
                code,
                n.getTitle(),
                n.getMessage(),
                n.getType(),
                readFlag,
                readFlag,
                n.getCreatedAt()
        );
    }
}
