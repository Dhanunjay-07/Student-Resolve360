package com.resolve360.service;

import com.resolve360.model.Department;
import com.resolve360.model.RequestLifecycleEvent;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.SystemSettings;
import com.resolve360.model.User;
import com.resolve360.repository.RequestLifecycleEventRepository;
import com.resolve360.repository.SystemSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Shared lifecycle hooks for SLA target snapshotting, genuine first-response capture,
 * and append-only resolution/reopen/close event history.
 */
@Service
public class RequestLifecycleService {

    private static final int FALLBACK_SLA_HOURS = 24;

    private final RequestLifecycleEventRepository lifecycleEventRepository;
    private final SystemSettingsRepository systemSettingsRepository;
    private final Clock clock;

    public RequestLifecycleService(
            RequestLifecycleEventRepository lifecycleEventRepository,
            SystemSettingsRepository systemSettingsRepository,
            Clock clock
    ) {
        this.lifecycleEventRepository = lifecycleEventRepository;
        this.systemSettingsRepository = systemSettingsRepository;
        this.clock = clock;
    }

    public LocalDateTime nowUtc() {
        return LocalDateTime.now(clock);
    }

    public int resolveEffectiveDefaultSlaHours(Department department) {
        if (department != null && department.getSlaHours() != null && department.getSlaHours() > 0) {
            return department.getSlaHours();
        }
        return systemSettingsRepository.findById(1L)
                .map(SystemSettings::getDefaultSlaHours)
                .filter(hours -> hours != null && hours > 0)
                .orElse(FALLBACK_SLA_HOURS);
    }

    /**
     * Captures the SLA target hours and deadline at creation so later setting updates
     * or reassignments do not rewrite historical SLA commitments.
     */
    public void snapshotSlaAtCreation(SupportRequest request, Department department) {
        if (request == null) {
            return;
        }
        LocalDateTime baseCreated = request.getCreatedAt() != null ? request.getCreatedAt() : nowUtc();
        request.setCreatedAt(baseCreated);

        if (request.getSlaTargetHours() == null || request.getSlaTargetHours() <= 0) {
            int effectiveHours = resolveEffectiveDefaultSlaHours(department);
            request.setSlaTargetHours(effectiveHours);
        }
        if (request.getSlaDueAt() == null) {
            request.setSlaDueAt(baseCreated.plusHours(request.getSlaTargetHours()));
        }
    }

    /**
     * Records the first genuine Staff/Admin response once and never overwrites it.
     */
    public boolean recordFirstResponseIfAbsent(SupportRequest request, User actor, LocalDateTime candidateTime) {
        if (request == null || request.getFirstRespondedAt() != null || !isResponderRole(actor)) {
            return false;
        }
        LocalDateTime effective = clampAtOrAfterCreation(
                request,
                candidateTime != null ? candidateTime : nowUtc()
        );
        request.setFirstRespondedAt(effective);
        return true;
    }

    public boolean isActiveWorkOrResolutionTransition(SupportRequest.Status nextStatus) {
        return nextStatus == SupportRequest.Status.IN_PROGRESS
                || nextStatus == SupportRequest.Status.WAITING
                || nextStatus == SupportRequest.Status.ESCALATED
                || nextStatus == SupportRequest.Status.RESOLVED
                || nextStatus == SupportRequest.Status.CLOSED;
    }

    /**
     * Applies resolution/reopen/close lifecycle rules and appends immutable history rows
     * without creating duplicates on idempotent retries or unrelated saves.
     */
    @Transactional
    public void recordStatusTransition(
            SupportRequest request,
            SupportRequest.Status prevStatus,
            SupportRequest.Status nextStatus,
            User actor,
            LocalDateTime transitionTime
    ) {
        if (request == null || nextStatus == null) {
            return;
        }
        LocalDateTime occurredAt = clampAtOrAfterCreation(
                request,
                transitionTime != null ? transitionTime : nowUtc()
        );
        Long actorId = actor != null ? actor.getId() : null;

        if (nextStatus == SupportRequest.Status.RESOLVED) {
            if (prevStatus == SupportRequest.Status.RESOLVED) {
                return;
            }
            recordFirstResponseIfAbsent(request, actor, occurredAt);
            int cycleNumber = (int) lifecycleEventRepository.countBySupportRequestIdAndEventType(
                    request.getId(),
                    RequestLifecycleEvent.EventType.RESOLVED
            ) + 1;
            request.setResolvedAt(occurredAt);
            Boolean slaMet = request.getSlaDueAt() != null
                    ? !occurredAt.isAfter(request.getSlaDueAt())
                    : null;

            RequestLifecycleEvent event = new RequestLifecycleEvent();
            event.setSupportRequest(request);
            event.setEventType(RequestLifecycleEvent.EventType.RESOLVED);
            event.setFromStatus(prevStatus != null ? prevStatus.name() : null);
            event.setToStatus(SupportRequest.Status.RESOLVED.name());
            event.setActorId(actorId);
            event.setCycleNumber(cycleNumber);
            event.setOccurredAt(occurredAt);
            event.setSlaMet(slaMet);
            lifecycleEventRepository.save(event);
            return;
        }

        if (nextStatus == SupportRequest.Status.CLOSED) {
            if (prevStatus == SupportRequest.Status.CLOSED) {
                return;
            }
            recordFirstResponseIfAbsent(request, actor, occurredAt);
            int existingResolvedCount = (int) lifecycleEventRepository.countBySupportRequestIdAndEventType(
                    request.getId(),
                    RequestLifecycleEvent.EventType.RESOLVED
            );
            if (prevStatus != SupportRequest.Status.RESOLVED && request.getResolvedAt() == null) {
                int cycleNumber = existingResolvedCount + 1;
                request.setResolvedAt(occurredAt);
                Boolean slaMet = request.getSlaDueAt() != null
                        ? !occurredAt.isAfter(request.getSlaDueAt())
                        : null;
                RequestLifecycleEvent resolvedEvent = new RequestLifecycleEvent();
                resolvedEvent.setSupportRequest(request);
                resolvedEvent.setEventType(RequestLifecycleEvent.EventType.RESOLVED);
                resolvedEvent.setFromStatus(prevStatus != null ? prevStatus.name() : null);
                resolvedEvent.setToStatus(SupportRequest.Status.RESOLVED.name());
                resolvedEvent.setActorId(actorId);
                resolvedEvent.setCycleNumber(cycleNumber);
                resolvedEvent.setOccurredAt(occurredAt);
                resolvedEvent.setSlaMet(slaMet);
                lifecycleEventRepository.save(resolvedEvent);
                existingResolvedCount = cycleNumber;
            }

            RequestLifecycleEvent closedEvent = new RequestLifecycleEvent();
            closedEvent.setSupportRequest(request);
            closedEvent.setEventType(RequestLifecycleEvent.EventType.CLOSED);
            closedEvent.setFromStatus(prevStatus != null ? prevStatus.name() : null);
            closedEvent.setToStatus(SupportRequest.Status.CLOSED.name());
            closedEvent.setActorId(actorId);
            closedEvent.setCycleNumber(Math.max(1, existingResolvedCount));
            closedEvent.setOccurredAt(occurredAt);
            closedEvent.setSlaMet(
                    request.getResolvedAt() != null && request.getSlaDueAt() != null
                            ? !request.getResolvedAt().isAfter(request.getSlaDueAt())
                            : null
            );
            lifecycleEventRepository.save(closedEvent);
            return;
        }

        if (prevStatus == SupportRequest.Status.RESOLVED || prevStatus == SupportRequest.Status.CLOSED) {
            int existingResolvedCount = (int) lifecycleEventRepository.countBySupportRequestIdAndEventType(
                    request.getId(),
                    RequestLifecycleEvent.EventType.RESOLVED
            );
            // Clear current-cycle resolution timestamp while preserving historical RESOLVED events
            request.setResolvedAt(null);

            RequestLifecycleEvent reopenedEvent = new RequestLifecycleEvent();
            reopenedEvent.setSupportRequest(request);
            reopenedEvent.setEventType(RequestLifecycleEvent.EventType.REOPENED);
            reopenedEvent.setFromStatus(prevStatus.name());
            reopenedEvent.setToStatus(nextStatus.name());
            reopenedEvent.setActorId(actorId);
            reopenedEvent.setCycleNumber(Math.max(1, existingResolvedCount));
            reopenedEvent.setOccurredAt(occurredAt);
            reopenedEvent.setSlaMet(null);
            lifecycleEventRepository.save(reopenedEvent);
        }
    }

    private boolean isResponderRole(User actor) {
        return actor != null
                && (actor.getRole() == User.Role.STAFF || actor.getRole() == User.Role.ADMIN);
    }

    private LocalDateTime clampAtOrAfterCreation(SupportRequest request, LocalDateTime candidate) {
        if (request.getCreatedAt() != null && candidate.isBefore(request.getCreatedAt())) {
            return request.getCreatedAt();
        }
        return candidate;
    }
}
