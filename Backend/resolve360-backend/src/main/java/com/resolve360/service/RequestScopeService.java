package com.resolve360.service;

import com.resolve360.model.Department;
import com.resolve360.model.Staff;
import com.resolve360.model.User;
import com.resolve360.repository.DepartmentRepository;
import com.resolve360.repository.RequestLifecycleEventRepository;
import com.resolve360.repository.StaffRepository;
import com.resolve360.repository.SupportRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Resolves authoritative request/dashboard/analytics visibility scope from authenticated users.
 */
@Service
public class RequestScopeService {

    public record RequestVisibilityScope(
            User.Role role,
            boolean organizationWide,
            boolean emptyScope,
            boolean unassignedOnly,
            Long departmentId,
            Long staffId,
            String scopeLabel,
            Long appliedDepartmentFilterId
    ) {
        public RequestVisibilityScope(
                User.Role role,
                boolean organizationWide,
                boolean emptyScope,
                Long departmentId,
                Long staffId,
                String scopeLabel,
                Long appliedDepartmentFilterId
        ) {
            this(role, organizationWide, emptyScope, false, departmentId, staffId, scopeLabel, appliedDepartmentFilterId);
        }

        public boolean isUnscopedAdmin() {
            return role == User.Role.ADMIN && departmentId == null && !emptyScope && !unassignedOnly;
        }
    }

    private final StaffRepository staffRepository;
    private final DepartmentRepository departmentRepository;
    private final SupportRequestRepository supportRequestRepository;
    private final RequestLifecycleEventRepository lifecycleEventRepository;

    public RequestScopeService(
            StaffRepository staffRepository,
            DepartmentRepository departmentRepository,
            SupportRequestRepository supportRequestRepository,
            RequestLifecycleEventRepository lifecycleEventRepository
    ) {
        this.staffRepository = staffRepository;
        this.departmentRepository = departmentRepository;
        this.supportRequestRepository = supportRequestRepository;
        this.lifecycleEventRepository = lifecycleEventRepository;
    }

    public RequestVisibilityScope resolveDashboardScope(User viewer) {
        return resolveScope(viewer, null, false, false);
    }

    public RequestVisibilityScope resolveAnalyticsScope(User viewer, Long requestedDepartmentId) {
        return resolveScope(viewer, requestedDepartmentId, false, true);
    }

    public RequestVisibilityScope resolveAnalyticsScope(
            User viewer,
            Long requestedDepartmentId,
            boolean unassignedOnly
    ) {
        return resolveScope(viewer, requestedDepartmentId, unassignedOnly, true);
    }

    private RequestVisibilityScope resolveScope(
            User viewer,
            Long requestedDepartmentId,
            boolean unassignedOnly,
            boolean analyticsEndpoint
    ) {
        if (viewer == null || viewer.getId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        if (viewer.getRole() != User.Role.ADMIN && viewer.getRole() != User.Role.STAFF) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only staff or administrators can access operational analytics"
            );
        }

        if (requestedDepartmentId != null && requestedDepartmentId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid department ID");
        }
        if (unassignedOnly && requestedDepartmentId != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot combine departmentId and unassigned filters"
            );
        }

        if (viewer.getRole() == User.Role.ADMIN) {
            if (unassignedOnly) {
                return new RequestVisibilityScope(
                        User.Role.ADMIN,
                        false,
                        false,
                        true,
                        null,
                        null,
                        "UNASSIGNED",
                        null
                );
            }
            if (requestedDepartmentId != null) {
                Department dept = departmentRepository.findById(requestedDepartmentId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Invalid department ID: department does not exist"
                        ));
                return new RequestVisibilityScope(
                        User.Role.ADMIN,
                        false,
                        false,
                        false,
                        dept.getId(),
                        null,
                        "DEPARTMENT",
                        dept.getId()
                );
            }
            return new RequestVisibilityScope(
                    User.Role.ADMIN,
                    true,
                    false,
                    false,
                    null,
                    null,
                    "ORGANIZATION",
                    null
            );
        }

        if (unassignedOnly) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Staff members cannot access organization-wide unassigned analytics"
            );
        }

        // STAFF strictly inherits the same scope as RequestServiceImpl.getVisibleRequests
        Staff staff = staffRepository.findByUserId(viewer.getId()).orElse(null);
        if (staff == null) {
            if (requestedDepartmentId != null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Staff members cannot access unauthorized department analytics"
                );
            }
            return new RequestVisibilityScope(
                    User.Role.STAFF,
                    false,
                    true,
                    false,
                    null,
                    null,
                    "STAFF_SCOPE",
                    null
            );
        }

        Long authorizedDeptId = staff.getDepartment() != null ? staff.getDepartment().getId() : null;
        if (requestedDepartmentId != null) {
            if (authorizedDeptId == null || !authorizedDeptId.equals(requestedDepartmentId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Staff members cannot access another department's analytics"
                );
            }
            // Narrow to authorized department only while keeping staff scope boundaries intact
            return new RequestVisibilityScope(
                    User.Role.STAFF,
                    false,
                    false,
                    false,
                    authorizedDeptId,
                    analyticsEndpoint ? null : staff.getId(),
                    "DEPARTMENT",
                    authorizedDeptId
            );
        }

        return new RequestVisibilityScope(
                User.Role.STAFF,
                false,
                false,
                false,
                authorizedDeptId,
                staff.getId(),
                "STAFF_SCOPE",
                null
        );
    }

    public List<SupportRequestRepository.StatusCountProjection> fetchRequestStatusCounts(
            RequestVisibilityScope scope
    ) {
        if (scope.emptyScope()) {
            return List.of();
        }
        if (scope.isUnscopedAdmin()) {
            return supportRequestRepository.countByStatusAll();
        }
        if (scope.unassignedOnly()) {
            return supportRequestRepository.countByStatusUnassigned();
        }
        if (scope.departmentId() != null && scope.staffId() != null) {
            return supportRequestRepository.countByStatusByDepartmentIdOrStaffId(
                    scope.departmentId(),
                    scope.staffId()
            );
        }
        if (scope.departmentId() != null) {
            return supportRequestRepository.countByStatusByDepartmentId(scope.departmentId());
        }
        return supportRequestRepository.countByStatusByStaffId(scope.staffId());
    }

    public List<SupportRequestRepository.MonthlyCountProjection> fetchMonthlyCreatedCounts(
            RequestVisibilityScope scope,
            LocalDateTime startInclusive,
            LocalDateTime endExclusive
    ) {
        if (scope.emptyScope()) {
            return List.of();
        }
        if (scope.isUnscopedAdmin()) {
            return supportRequestRepository.countCreatedByMonthAll(startInclusive, endExclusive);
        }
        if (scope.unassignedOnly()) {
            return supportRequestRepository.countCreatedByMonthUnassigned(startInclusive, endExclusive);
        }
        if (scope.departmentId() != null && scope.staffId() != null) {
            return supportRequestRepository.countCreatedByMonthByDepartmentIdOrStaffId(
                    scope.departmentId(),
                    scope.staffId(),
                    startInclusive,
                    endExclusive
            );
        }
        if (scope.departmentId() != null) {
            return supportRequestRepository.countCreatedByMonthByDepartmentId(
                    scope.departmentId(),
                    startInclusive,
                    endExclusive
            );
        }
        return supportRequestRepository.countCreatedByMonthByStaffId(
                scope.staffId(),
                startInclusive,
                endExclusive
        );
    }

    public List<RequestLifecycleEventRepository.MonthlyEventCountProjection> fetchMonthlyResolvedEventCounts(
            RequestVisibilityScope scope,
            LocalDateTime startInclusive,
            LocalDateTime endExclusive
    ) {
        if (scope.emptyScope()) {
            return List.of();
        }
        if (scope.isUnscopedAdmin()) {
            return lifecycleEventRepository.countResolvedEventsByMonthAll(startInclusive, endExclusive);
        }
        if (scope.unassignedOnly()) {
            return lifecycleEventRepository.countResolvedEventsByMonthUnassigned(startInclusive, endExclusive);
        }
        if (scope.departmentId() != null && scope.staffId() != null) {
            return lifecycleEventRepository.countResolvedEventsByMonthByDepartmentIdOrStaffId(
                    scope.departmentId(),
                    scope.staffId(),
                    startInclusive,
                    endExclusive
            );
        }
        if (scope.departmentId() != null) {
            return lifecycleEventRepository.countResolvedEventsByMonthByDepartmentId(
                    scope.departmentId(),
                    startInclusive,
                    endExclusive
            );
        }
        return lifecycleEventRepository.countResolvedEventsByMonthByStaffId(
                scope.staffId(),
                startInclusive,
                endExclusive
        );
    }

    public List<SupportRequestRepository.DepartmentCountProjection> fetchDepartmentCounts(
            RequestVisibilityScope scope
    ) {
        if (scope.emptyScope()) {
            return List.of();
        }
        if (scope.isUnscopedAdmin()) {
            return supportRequestRepository.countByDepartmentAll();
        }
        if (scope.unassignedOnly()) {
            return supportRequestRepository.countByDepartmentUnassigned();
        }
        if (scope.departmentId() != null && scope.staffId() != null) {
            return supportRequestRepository.countByDepartmentByDepartmentIdOrStaffId(
                    scope.departmentId(),
                    scope.staffId()
            );
        }
        if (scope.departmentId() != null) {
            return supportRequestRepository.countByDepartmentByDepartmentId(scope.departmentId());
        }
        return supportRequestRepository.countByDepartmentByStaffId(scope.staffId());
    }

    public List<SupportRequestRepository.FirstResponseTimestampsProjection> fetchFirstResponseTimestamps(
            RequestVisibilityScope scope
    ) {
        if (scope.emptyScope()) {
            return List.of();
        }
        if (scope.isUnscopedAdmin()) {
            return supportRequestRepository.findFirstResponseTimestampsAll();
        }
        if (scope.unassignedOnly()) {
            return supportRequestRepository.findFirstResponseTimestampsUnassigned();
        }
        if (scope.departmentId() != null && scope.staffId() != null) {
            return supportRequestRepository.findFirstResponseTimestampsByDepartmentIdOrStaffId(
                    scope.departmentId(),
                    scope.staffId()
            );
        }
        if (scope.departmentId() != null) {
            return supportRequestRepository.findFirstResponseTimestampsByDepartmentId(scope.departmentId());
        }
        return supportRequestRepository.findFirstResponseTimestampsByStaffId(scope.staffId());
    }

    public SupportRequestRepository.SlaAggregateProjection fetchSlaAggregate(
            RequestVisibilityScope scope,
            LocalDateTime now
    ) {
        if (scope.emptyScope()) {
            return null;
        }
        if (scope.isUnscopedAdmin()) {
            return supportRequestRepository.aggregateSlaAll(now);
        }
        if (scope.unassignedOnly()) {
            return supportRequestRepository.aggregateSlaUnassigned(now);
        }
        if (scope.departmentId() != null && scope.staffId() != null) {
            return supportRequestRepository.aggregateSlaByDepartmentIdOrStaffId(
                    scope.departmentId(),
                    scope.staffId(),
                    now
            );
        }
        if (scope.departmentId() != null) {
            return supportRequestRepository.aggregateSlaByDepartmentId(scope.departmentId(), now);
        }
        return supportRequestRepository.aggregateSlaByStaffId(scope.staffId(), now);
    }
}
