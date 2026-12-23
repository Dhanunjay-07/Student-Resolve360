package com.resolve360.service;

import com.resolve360.model.Notification;
import com.resolve360.model.RequestHistory;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import com.resolve360.repository.NotificationRepository;
import com.resolve360.repository.RequestHistoryRepository;
import com.resolve360.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class RequestActivityService {

    private final RequestHistoryRepository historyRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Autowired(required = false)
    private Clock clock = Clock.systemUTC();

    public RequestActivityService(
            RequestHistoryRepository historyRepository,
            NotificationRepository notificationRepository,
            UserRepository userRepository
    ) {
        this.historyRepository = historyRepository;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    public void recordHistory(
            SupportRequest request,
            String title,
            String description,
            String previousStatus,
            String newStatus,
            String actorName,
            String remarks
    ) {
        RequestHistory entry = new RequestHistory();
        entry.setSupportRequest(request);
        entry.setTitle(title);
        entry.setDescription(description);
        entry.setPreviousStatus(previousStatus);
        entry.setNewStatus(newStatus);
        entry.setUpdatedBy(actorName);
        entry.setRemarks(remarks);
        entry.setDepartmentName(request.getDepartment() != null ? request.getDepartment().getDepartmentName() : null);
        entry.setUpdatedAt(LocalDateTime.now(clock));
        historyRepository.save(entry);
    }

    public void notifyUser(
            User recipient,
            SupportRequest request,
            String title,
            String message,
            Notification.NotificationType type
    ) {
        if (recipient == null) {
            return;
        }
        Notification notification = new Notification();
        notification.setUser(recipient);
        notification.setSupportRequest(request);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setType(type);
        notification.setIsRead(false);
        notification.setCreatedAt(LocalDateTime.now(clock));
        notificationRepository.save(notification);
    }

    public void notifyAdmins(
            SupportRequest request,
            String title,
            String message,
            Notification.NotificationType type
    ) {
        List<User> admins = userRepository.findByRole(User.Role.ADMIN);
        for (User admin : admins) {
            if (!Boolean.FALSE.equals(admin.getActive())) {
                notifyUser(admin, request, title, message, type);
            }
        }
    }
}
