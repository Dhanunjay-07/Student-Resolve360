package com.resolve360.service;

import com.resolve360.dto.NotificationResponseDTO;
import com.resolve360.model.Notification;
import com.resolve360.model.User;

import java.util.List;

public interface NotificationService {

    Notification createNotification(Notification notification);

    Notification getNotificationById(Long id);

    List<Notification> getAllNotifications();

    List<Notification> getNotificationsByUser(Long userId);

    List<NotificationResponseDTO> getMyNotifications(User user);

    Notification markAsRead(Long id);

    NotificationResponseDTO markAsReadForUser(Long id, User user);

    void markAllAsReadForUser(User user);

    void deleteNotification(Long id);
}
