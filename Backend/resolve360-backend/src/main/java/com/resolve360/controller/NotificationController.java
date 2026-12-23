package com.resolve360.controller;

import com.resolve360.dto.NotificationResponseDTO;
import com.resolve360.model.Notification;
import com.resolve360.model.User;
import com.resolve360.security.CurrentUserService;
import com.resolve360.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;

    public NotificationController(
            NotificationService notificationService,
            CurrentUserService currentUserService
    ) {
        this.notificationService = notificationService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    public ResponseEntity<NotificationResponseDTO> createNotification(
            Authentication authentication,
            @RequestBody Notification notification
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        if (actor.getRole() == User.Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Students cannot broadcast notifications");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(NotificationResponseDTO.from(notificationService.createNotification(notification)));
    }

    @GetMapping("/my")
    public ResponseEntity<List<NotificationResponseDTO>> getMyNotifications(Authentication authentication) {
        User user = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(notificationService.getMyNotifications(user));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead(Authentication authentication) {
        User user = currentUserService.requireCurrentUser(authentication);
        notificationService.markAllAsReadForUser(user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<NotificationResponseDTO> getNotificationById(
            Authentication authentication,
            @PathVariable Long id
    ) {
        User user = currentUserService.requireCurrentUser(authentication);
        Notification n = notificationService.getNotificationById(id);
        Long ownerId = n.getUser() != null ? n.getUser().getId() : null;
        if (user.getRole() != User.Role.ADMIN && !user.getId().equals(ownerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return ResponseEntity.ok(NotificationResponseDTO.from(n));
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponseDTO>> getAllNotifications(Authentication authentication) {
        User user = currentUserService.requireCurrentUser(authentication);
        if (user.getRole() == User.Role.ADMIN) {
            return ResponseEntity.ok(
                    notificationService.getAllNotifications().stream()
                            .map(NotificationResponseDTO::from)
                            .toList()
            );
        }
        return ResponseEntity.ok(notificationService.getMyNotifications(user));
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<List<NotificationResponseDTO>> getNotificationsByUser(
            Authentication authentication,
            @PathVariable Long userId
    ) {
        User user = currentUserService.requireCurrentUser(authentication);
        if (user.getRole() != User.Role.ADMIN && !user.getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot read another user's notifications");
        }
        return ResponseEntity.ok(
                notificationService.getNotificationsByUser(userId).stream()
                        .map(NotificationResponseDTO::from)
                        .toList()
        );
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<NotificationResponseDTO> markAsRead(
            Authentication authentication,
            @PathVariable Long id
    ) {
        User user = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(notificationService.markAsReadForUser(id, user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteNotification(
            Authentication authentication,
            @PathVariable Long id
    ) {
        User user = currentUserService.requireCurrentUser(authentication);
        if (user.getRole() != User.Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only administrators can delete notifications");
        }
        notificationService.deleteNotification(id);
        return ResponseEntity.noContent().build();
    }
}
