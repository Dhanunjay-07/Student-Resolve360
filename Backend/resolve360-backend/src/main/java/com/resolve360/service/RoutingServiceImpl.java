package com.resolve360.service;

import com.resolve360.dto.SupportRequestResponseDTO;
import com.resolve360.model.Department;
import com.resolve360.model.Notification;
import com.resolve360.model.Staff;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import com.resolve360.repository.DepartmentRepository;
import com.resolve360.repository.StaffRepository;
import com.resolve360.repository.SupportRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RoutingServiceImpl implements RoutingService {

    private static final List<SupportRequest.Status> TERMINAL_STATUSES = List.of(
            SupportRequest.Status.RESOLVED,
            SupportRequest.Status.CLOSED
    );

    private final ConcurrentHashMap<Long, Object> departmentAssignmentLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, AtomicInteger> inFlightReservations = new ConcurrentHashMap<>();

    @Autowired
    private SupportRequestRepository supportRequestRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private StaffRepository staffRepository;

    @Autowired
    private SupportRequestMapper requestMapper;

    @Autowired
    private RequestActivityService activityService;

    @Autowired(required = false)
    private Clock clock = Clock.systemUTC();

    @Override
    @Transactional
    public SupportRequest assignDepartment(Long requestId, Long departmentId) {
        SupportRequest request = supportRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support request not found"));

        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));

        String prev = request.getStatus() != null ? request.getStatus().name() : null;
        request.setDepartment(department);
        if (request.getStaff() != null
                && (request.getStaff().getDepartment() == null
                || !department.getId().equals(request.getStaff().getDepartment().getId()))) {
            request.setStaff(null);
        }
        request.setStatus(SupportRequest.Status.ASSIGNED);
        request.setUpdatedAt(LocalDateTime.now(clock));

        SupportRequest saved = supportRequestRepository.save(request);
        activityService.recordHistory(
                saved,
                "Routed to " + department.getDepartmentName(),
                "Assigned to " + department.getDepartmentName() + ".",
                prev,
                saved.getStatus().name(),
                "System",
                "Department assignment"
        );
        return saved;
    }

    @Override
    @Transactional
    public SupportRequest assignStaff(Long requestId, Long staffId) {
        SupportRequest request = supportRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support request not found"));

        Staff staff = resolveStaff(staffId);

        if (!isStaffEligible(staff)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Staff is not active or available");
        }

        if (request.getDepartment() == null
                || staff.getDepartment() == null
                || !request.getDepartment().getId().equals(staff.getDepartment().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Staff does not belong to the assigned department");
        }

        String prev = request.getStatus() != null ? request.getStatus().name() : null;
        request.setStaff(staff);
        if (request.getStatus() == SupportRequest.Status.SUBMITTED
                || request.getStatus() == SupportRequest.Status.ANALYZING
                || request.getStatus() == SupportRequest.Status.ASSIGNED) {
            request.setStatus(SupportRequest.Status.IN_PROGRESS);
        }
        request.setUpdatedAt(LocalDateTime.now(clock));
        SupportRequest saved = supportRequestRepository.saveAndFlush(request);
        String staffName = staff.getUser() != null ? staff.getUser().getName() : ("Staff #" + staff.getId());
        activityService.recordHistory(
                saved,
                "Assigned to " + staffName,
                "Assigned to available staff member " + staffName + ".",
                prev,
                saved.getStatus().name(),
                "System",
                "Staff assignment"
        );
        String code = saved.getTicketCode() != null ? saved.getTicketCode() : ("#" + saved.getId());
        if (staff.getUser() != null) {
            activityService.notifyUser(
                    staff.getUser(),
                    saved,
                    String.format("Ticket %s Assigned to You", code),
                    String.format("Request %s has been assigned to your queue.", code),
                    Notification.NotificationType.REQUEST_ASSIGNED
            );
        }
        User studentUser = saved.getStudent() != null ? saved.getStudent().getUser() : null;
        if (studentUser != null) {
            activityService.notifyUser(
                    studentUser,
                    saved,
                    String.format("Request %s Assigned", code),
                    String.format("Assigned to %s in %s.", staffName, request.getDepartment().getDepartmentName()),
                    Notification.NotificationType.REQUEST_ASSIGNED
            );
        }
        return saved;
    }

    @Override
    public Optional<Staff> findFirstAvailableStaff(Long departmentId) {
        return findLeastLoadedAvailableStaff(departmentId);
    }

    @Override
    public Optional<Staff> findLeastLoadedAvailableStaff(Long departmentId) {
        if (departmentId == null) {
            return Optional.empty();
        }
        Object lock = departmentAssignmentLocks.computeIfAbsent(departmentId, id -> new Object());
        synchronized (lock) {
            return selectLeastLoadedEligibleStaff(departmentId, false);
        }
    }

    @Override
    public Optional<Staff> reserveLeastLoadedAvailableStaffForRequest(Long departmentId) {
        if (departmentId == null) {
            return Optional.empty();
        }
        Object lock = departmentAssignmentLocks.computeIfAbsent(departmentId, id -> new Object());
        synchronized (lock) {
            Optional<Staff> selected = selectLeastLoadedEligibleStaff(departmentId, true);
            selected.ifPresent(this::trackInFlightReservation);
            return selected;
        }
    }

    @Override
    @Transactional
    public int assignUnassignedRequestsForDepartment(Long departmentId) {
        if (departmentId == null) {
            return 0;
        }
        Object lock = departmentAssignmentLocks.computeIfAbsent(departmentId, id -> new Object());
        synchronized (lock) {
            List<SupportRequest> awaiting = supportRequestRepository
                    .findByDepartmentIdAndStaffIsNullAndStatusNotInOrderByCreatedAtAsc(departmentId, TERMINAL_STATUSES);
            int assignedCount = 0;
            for (SupportRequest request : awaiting) {
                Optional<Staff> eligible = selectLeastLoadedEligibleStaff(departmentId, false);
                if (eligible.isEmpty()) {
                    break;
                }
                assignStaff(request.getId(), eligible.get().getId());
                assignedCount++;
            }
            return assignedCount;
        }
    }

    @Override
    @Transactional
    public SupportRequest autoAssign(Long requestId) {
        SupportRequest request = supportRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support request not found"));

        if (request.getDepartment() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department must be assigned first");
        }

        Object lock = departmentAssignmentLocks.computeIfAbsent(request.getDepartment().getId(), id -> new Object());
        synchronized (lock) {
            Staff selectedStaff = selectLeastLoadedEligibleStaff(request.getDepartment().getId(), false)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "No available staff in this department"
                    ));
            return assignStaff(requestId, selectedStaff.getId());
        }
    }

    @Override
    @Transactional
    public SupportRequestResponseDTO assignDepartmentAndStaff(
            Long requestId,
            Long departmentId,
            Long staffId,
            User actor
    ) {
        if (departmentId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "departmentId is required");
        }
        SupportRequest request = supportRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support request not found"));

        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));

        Staff staff = null;
        if (staffId != null) {
            staff = resolveStaff(staffId);
            if (!isStaffEligible(staff)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Staff is not active or available");
            }
            if (staff.getDepartment() == null || !department.getId().equals(staff.getDepartment().getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Staff does not belong to the selected department");
            }
        }

        String prev = request.getStatus() != null ? request.getStatus().name() : null;
        request.setDepartment(department);
        request.setStaff(staff);
        if (staff != null && (request.getStatus() == SupportRequest.Status.SUBMITTED
                || request.getStatus() == SupportRequest.Status.ANALYZING
                || request.getStatus() == SupportRequest.Status.ASSIGNED)) {
            request.setStatus(SupportRequest.Status.IN_PROGRESS);
        } else if (request.getStatus() == SupportRequest.Status.SUBMITTED
                || request.getStatus() == SupportRequest.Status.ANALYZING) {
            request.setStatus(SupportRequest.Status.ASSIGNED);
        }
        request.setUpdatedAt(LocalDateTime.now(clock));

        SupportRequest saved = supportRequestRepository.save(request);
        String actorName = actor != null ? actor.getName() : "Administrator";
        String staffName = staff != null && staff.getUser() != null ? staff.getUser().getName() : null;

        activityService.recordHistory(
                saved,
                staffName != null
                        ? "Assigned to " + staffName
                        : "Routed to " + department.getDepartmentName(),
                String.format("Triaged by %s (%s).", actorName, department.getDepartmentName()),
                prev,
                saved.getStatus().name(),
                actorName,
                "Request routed"
        );

        String code = saved.getTicketCode() != null ? saved.getTicketCode() : ("#" + saved.getId());
        if (staff != null && staff.getUser() != null) {
            activityService.notifyUser(
                    staff.getUser(),
                    saved,
                    String.format("Ticket %s Assigned to You", code),
                    String.format("%s assigned %s to your queue.", actorName, code),
                    Notification.NotificationType.REQUEST_ASSIGNED
            );
        }

        User studentUser = saved.getStudent() != null ? saved.getStudent().getUser() : null;
        if (studentUser != null) {
            activityService.notifyUser(
                    studentUser,
                    saved,
                    String.format("Request %s Assigned", code),
                    staffName != null
                            ? String.format("Assigned to %s in %s.", staffName, department.getDepartmentName())
                            : String.format("Routed to %s.", department.getDepartmentName()),
                    Notification.NotificationType.REQUEST_ASSIGNED
            );
        }

        return requestMapper.toDto(saved, actor);
    }

    private Optional<Staff> selectLeastLoadedEligibleStaff(Long departmentId, boolean includeInFlight) {
        List<Staff> candidates = staffRepository.findByDepartmentIdAndAvailableTrue(departmentId).stream()
                .filter(this::isStaffEligible)
                .filter(s -> s.getDepartment() != null && departmentId.equals(s.getDepartment().getId()))
                .toList();

        if (candidates.isEmpty()) {
            return Optional.empty();
        }

        return candidates.stream()
                .min(Comparator
                        .comparingLong((Staff s) -> effectiveActiveWorkload(s.getId(), includeInFlight))
                        .thenComparing(Staff::getId));
    }

    private long effectiveActiveWorkload(Long staffId, boolean includeInFlight) {
        long committed = supportRequestRepository.countByStaffIdAndStatusNotIn(staffId, TERMINAL_STATUSES);
        if (!includeInFlight) {
            return committed;
        }
        AtomicInteger reserved = inFlightReservations.get(staffId);
        return committed + (reserved != null ? Math.max(0, reserved.get()) : 0);
    }

    private void trackInFlightReservation(Staff staff) {
        if (staff.getId() == null || !TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        AtomicInteger counter = inFlightReservations.computeIfAbsent(staff.getId(), id -> new AtomicInteger(0));
        counter.incrementAndGet();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                counter.updateAndGet(val -> Math.max(0, val - 1));
            }
        });
    }

    private boolean isStaffEligible(Staff staff) {
        return staff != null
                && Boolean.TRUE.equals(staff.getAvailable())
                && (staff.getUser() == null || !Boolean.FALSE.equals(staff.getUser().getActive()));
    }

    private Staff resolveStaff(Long staffOrUserId) {
        return staffRepository.findById(staffOrUserId)
                .or(() -> staffRepository.findByUserId(staffOrUserId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Staff not found"));
    }
}
