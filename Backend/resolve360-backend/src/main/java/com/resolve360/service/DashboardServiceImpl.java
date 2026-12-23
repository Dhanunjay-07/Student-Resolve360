package com.resolve360.service;

import com.resolve360.dto.DashboardResponseDTO;
import com.resolve360.model.Notification;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.Task;
import com.resolve360.model.User;
import com.resolve360.repository.NotificationRepository;
import com.resolve360.repository.SupportRequestRepository;
import com.resolve360.repository.TaskRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardServiceImpl implements DashboardService {

    @Autowired
    private SupportRequestRepository supportRequestRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private RequestScopeService requestScopeService;

    @Override
    public Map<String, Object> getDashboardStats() {
        throw new UnsupportedOperationException(
                "Unscoped getDashboardStats() is disabled; call getDashboardStats(User viewer)"
        );
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardResponseDTO getDashboardStats(User viewer) {
        RequestScopeService.RequestVisibilityScope scope =
                requestScopeService.resolveDashboardScope(viewer);
        return aggregateForScope(scope);
    }

    private DashboardResponseDTO aggregateForScope(RequestScopeService.RequestVisibilityScope scope) {
        EnumMap<SupportRequest.Status, Long> reqCounts = new EnumMap<>(SupportRequest.Status.class);
        for (SupportRequest.Status s : SupportRequest.Status.values()) {
            reqCounts.put(s, 0L);
        }

        if (!scope.emptyScope()) {
            List<SupportRequestRepository.StatusCountProjection> rows =
                    requestScopeService.fetchRequestStatusCounts(scope);
            for (SupportRequestRepository.StatusCountProjection row : rows) {
                if (row.getStatus() != null) {
                    reqCounts.put(row.getStatus(), row.getCount());
                }
            }
        }

        long submitted = reqCounts.get(SupportRequest.Status.SUBMITTED);
        long analyzing = reqCounts.get(SupportRequest.Status.ANALYZING);
        long assigned = reqCounts.get(SupportRequest.Status.ASSIGNED);
        long inProgress = reqCounts.get(SupportRequest.Status.IN_PROGRESS);
        long waiting = reqCounts.get(SupportRequest.Status.WAITING);
        long resolved = reqCounts.get(SupportRequest.Status.RESOLVED);
        long closed = reqCounts.get(SupportRequest.Status.CLOSED);
        long escalated = reqCounts.get(SupportRequest.Status.ESCALATED);

        long totalRequests = submitted + analyzing + assigned + inProgress
                + waiting + resolved + closed + escalated;
        long openRequests = submitted + analyzing + assigned + escalated;
        long pendingRequests = waiting;

        EnumMap<Task.TaskStatus, Long> taskCounts = new EnumMap<>(Task.TaskStatus.class);
        for (Task.TaskStatus s : Task.TaskStatus.values()) {
            taskCounts.put(s, 0L);
        }
        long totalTasks = 0L;
        if (!scope.emptyScope()) {
            List<TaskRepository.TaskStatusCountProjection> taskRows = fetchTaskStatusCounts(scope);
            for (TaskRepository.TaskStatusCountProjection row : taskRows) {
                if (row.getStatus() != null) {
                    taskCounts.put(row.getStatus(), row.getCount());
                }
                totalTasks += row.getCount();
            }
        }

        return new DashboardResponseDTO(
                totalRequests,
                totalTasks,
                submitted,
                analyzing,
                assigned,
                inProgress,
                waiting,
                resolved,
                closed,
                escalated,
                openRequests,
                pendingRequests,
                taskCounts.get(Task.TaskStatus.PENDING),
                taskCounts.get(Task.TaskStatus.IN_PROGRESS),
                taskCounts.get(Task.TaskStatus.COMPLETED),
                taskCounts.get(Task.TaskStatus.BLOCKED)
        );
    }

    private List<TaskRepository.TaskStatusCountProjection> fetchTaskStatusCounts(
            RequestScopeService.RequestVisibilityScope scope
    ) {
        if (scope.isUnscopedAdmin()) {
            return taskRepository.countByStatusAll();
        }
        if (scope.departmentId() != null && scope.staffId() != null) {
            return taskRepository.countByStatusByDepartmentIdOrStaffId(
                    scope.departmentId(),
                    scope.staffId()
            );
        }
        return taskRepository.countByStatusByStaffId(scope.staffId());
    }

    @Override
    public Map<String, Object> getUserDashboard(Long userId) {
        Map<String, Object> dashboard = new HashMap<>();

        List<Notification> notifications =
                notificationRepository.findByUserId(userId);

        long unreadCount =
                notificationRepository.countByUserIdAndIsReadFalse(userId);

        dashboard.put("notifications", notifications);
        dashboard.put("totalNotifications", notifications.size());
        dashboard.put("unreadNotifications", unreadCount);

        return dashboard;
    }
}