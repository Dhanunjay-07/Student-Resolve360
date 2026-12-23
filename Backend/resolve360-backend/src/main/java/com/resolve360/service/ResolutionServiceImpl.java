package com.resolve360.service;

import com.resolve360.model.Notification;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import com.resolve360.repository.SupportRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ResolutionServiceImpl implements ResolutionService {

    @Autowired
    private SupportRequestRepository supportRequestRepository;

    @Autowired
    private RequestService requestService;

    @Autowired(required = false)
    private RequestActivityService activityService;

    @Autowired
    private RequestLifecycleService lifecycleService;

    @Override
    @Transactional
    public SupportRequest resolveRequest(Long requestId, String remarks, User actor) {
        SupportRequest request = requireAuthorizedRequest(requestId, actor);
        SupportRequest.Status prevStatus = request.getStatus();
        String prev = prevStatus != null ? prevStatus.name() : null;
        LocalDateTime now = lifecycleService.nowUtc();

        request.setStatus(SupportRequest.Status.RESOLVED);
        if (StringUtils.hasText(remarks)) {
            request.setResolutionNote(remarks.trim());
        }
        lifecycleService.recordStatusTransition(request, prevStatus, SupportRequest.Status.RESOLVED, actor, now);
        request.setUpdatedAt(now);

        SupportRequest saved = supportRequestRepository.save(request);

        if (activityService != null) {
            String note = StringUtils.hasText(remarks) ? remarks.trim() : "Request marked as resolved.";
            activityService.recordHistory(
                    saved,
                    "Request Resolved",
                    note,
                    prev,
                    SupportRequest.Status.RESOLVED.name(),
                    actor.getName(),
                    note
            );
            User studentUser = saved.getStudent() != null ? saved.getStudent().getUser() : null;
            if (studentUser != null) {
                String code = saved.getTicketCode() != null ? saved.getTicketCode() : ("#" + saved.getId());
                activityService.notifyUser(
                        studentUser,
                        saved,
                        String.format("Request %s Resolved", code),
                        String.format("Your request \"%s\" has been resolved.", saved.getTitle()),
                        Notification.NotificationType.REQUEST_RESOLVED
                );
            }
        }
        return saved;
    }

    @Override
    @Transactional
    public SupportRequest reopenRequest(Long requestId, User actor) {
        SupportRequest request = requireAuthorizedRequest(requestId, actor);

        if (request.getStatus() != SupportRequest.Status.RESOLVED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only resolved requests can be reopened");
        }

        SupportRequest.Status prevStatus = request.getStatus();
        LocalDateTime now = lifecycleService.nowUtc();
        request.setStatus(SupportRequest.Status.IN_PROGRESS);
        lifecycleService.recordStatusTransition(request, prevStatus, SupportRequest.Status.IN_PROGRESS, actor, now);
        request.setUpdatedAt(now);

        SupportRequest saved = supportRequestRepository.save(request);
        if (activityService != null) {
            activityService.recordHistory(
                    saved,
                    "Request Reopened",
                    "Request reopened for additional follow-up.",
                    SupportRequest.Status.RESOLVED.name(),
                    SupportRequest.Status.IN_PROGRESS.name(),
                    actor.getName(),
                    "Reopened"
            );
        }
        return saved;
    }

    @Override
    @Transactional
    public SupportRequest closeRequest(Long requestId, User actor) {
        SupportRequest request = requireAuthorizedRequest(requestId, actor);

        if (request.getStatus() != SupportRequest.Status.RESOLVED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only resolved requests can be closed");
        }

        SupportRequest.Status prevStatus = request.getStatus();
        LocalDateTime now = lifecycleService.nowUtc();
        request.setStatus(SupportRequest.Status.CLOSED);
        lifecycleService.recordStatusTransition(request, prevStatus, SupportRequest.Status.CLOSED, actor, now);
        request.setUpdatedAt(now);

        SupportRequest saved = supportRequestRepository.save(request);
        if (activityService != null) {
            activityService.recordHistory(
                    saved,
                    "Request Closed",
                    "Request formally closed.",
                    SupportRequest.Status.RESOLVED.name(),
                    SupportRequest.Status.CLOSED.name(),
                    actor.getName(),
                    "Closed"
            );
        }
        return saved;
    }

    @Override
    public List<SupportRequest> getResolvedRequests(User viewer) {
        requireStaffOrAdmin(viewer);
        List<SupportRequest> resolved = supportRequestRepository.findByStatus(SupportRequest.Status.RESOLVED);
        if (viewer.getRole() == User.Role.ADMIN) {
            return resolved;
        }
        return resolved.stream()
                .filter(req -> canStaffAccess(req, viewer))
                .toList();
    }

    private SupportRequest requireAuthorizedRequest(Long requestId, User actor) {
        requireStaffOrAdmin(actor);
        SupportRequest request = getRequest(requestId);
        requestService.assertCanAccessRequest(request, actor);
        return request;
    }

    private void requireStaffOrAdmin(User user) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (user.getRole() != User.Role.ADMIN && user.getRole() != User.Role.STAFF) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only support staff or administrators can access resolutions");
        }
    }

    private boolean canStaffAccess(SupportRequest request, User viewer) {
        try {
            requestService.assertCanAccessRequest(request, viewer);
            return true;
        } catch (ResponseStatusException ex) {
            return false;
        }
    }

    private SupportRequest getRequest(Long requestId) {
        return supportRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support request not found"));
    }
}
