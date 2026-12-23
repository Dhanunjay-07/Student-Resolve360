package com.resolve360.service;

import com.resolve360.dto.RequestAttachmentDTO;
import com.resolve360.dto.RequestCommentCreateDTO;
import com.resolve360.dto.RequestCommentDTO;
import com.resolve360.dto.RequestHistoryDTO;
import com.resolve360.dto.RequestStatusUpdateDTO;
import com.resolve360.dto.SupportRequestDTO;
import com.resolve360.dto.SupportRequestResponseDTO;
import com.resolve360.model.Department;
import com.resolve360.model.Notification;
import com.resolve360.model.RequestAttachment;
import com.resolve360.model.RequestComment;
import com.resolve360.model.Staff;
import com.resolve360.model.Student;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import com.resolve360.repository.DepartmentRepository;
import com.resolve360.repository.RequestAttachmentRepository;
import com.resolve360.repository.RequestCommentRepository;
import com.resolve360.repository.RequestHistoryRepository;
import com.resolve360.repository.StaffRepository;
import com.resolve360.repository.StudentRepository;
import com.resolve360.repository.SupportRequestRepository;
import com.resolve360.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class RequestServiceImpl implements RequestService {

    private static final Logger log = LoggerFactory.getLogger(RequestServiceImpl.class);
    private static final long MAX_ATTACHMENT_BYTES = 10L * 1024L * 1024L;
    private static final Set<String> ALLOWED_ATTACHMENT_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/webp",
            "image/gif",
            "text/plain",
            "text/csv",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );
    private static final Set<String> ALLOWED_ATTACHMENT_EXTENSIONS = Set.of(
            "pdf", "png", "jpg", "jpeg", "webp", "gif", "txt", "csv", "doc", "docx", "xlsx"
    );

    private final SupportRequestRepository supportRequestRepository;
    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final RequestCommentRepository commentRepository;
    private final RequestHistoryRepository historyRepository;
    private final RequestAttachmentRepository attachmentRepository;
    private final SupportRequestMapper requestMapper;
    private final RequestActivityService activityService;
    private final RequestLifecycleService lifecycleService;
    private final AIService aiService;
    private final Path storageRoot;

    @Autowired(required = false)
    private DepartmentMatchingService departmentMatchingService;

    @Autowired(required = false)
    private RoutingService routingService;

    public RequestServiceImpl(
            SupportRequestRepository supportRequestRepository,
            StudentRepository studentRepository,
            StaffRepository staffRepository,
            DepartmentRepository departmentRepository,
            UserRepository userRepository,
            RequestCommentRepository commentRepository,
            RequestHistoryRepository historyRepository,
            RequestAttachmentRepository attachmentRepository,
            SupportRequestMapper requestMapper,
            RequestActivityService activityService,
            RequestLifecycleService lifecycleService,
            AIService aiService,
            @Value("${app.attachments.storage-dir:./uploads/attachments}") String storageDir
    ) {
        this.supportRequestRepository = supportRequestRepository;
        this.studentRepository = studentRepository;
        this.staffRepository = staffRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.historyRepository = historyRepository;
        this.attachmentRepository = attachmentRepository;
        this.requestMapper = requestMapper;
        this.activityService = activityService;
        this.lifecycleService = lifecycleService;
        this.aiService = aiService;
        this.storageRoot = Paths.get(storageDir).toAbsolutePath().normalize();
    }

    @Override
    public SupportRequest createRequest(SupportRequest request) {
        return supportRequestRepository.save(request);
    }

    @Override
    @Transactional
    public SupportRequestResponseDTO createFromDto(SupportRequestDTO dto, User actor) {
        if (!StringUtils.hasText(dto.getTitle()) || !StringUtils.hasText(dto.getDescription())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title and description are required");
        }

        Student student = resolveStudentForCreation(dto, actor);
        Department department = dto.getDepartmentId() != null
                ? departmentRepository.findById(dto.getDepartmentId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"))
                : null;

        LocalDateTime now = lifecycleService.nowUtc();
        SupportRequest request = new SupportRequest();
        request.setStudent(student);
        request.setTitle(dto.getTitle().trim());
        request.setDescription(dto.getDescription().trim());
        request.setCategory(StringUtils.hasText(dto.getCategory()) ? dto.getCategory().trim() : "General Student Services");
        request.setPriority(StringUtils.hasText(dto.getPriority()) ? dto.getPriority().trim().toUpperCase() : "MEDIUM");
        request.setUrgency(StringUtils.hasText(dto.getUrgency()) ? dto.getUrgency().trim().toUpperCase() : request.getPriority());
        request.setStatus(department != null ? SupportRequest.Status.ASSIGNED : SupportRequest.Status.SUBMITTED);
        request.setDepartment(department);
        request.setContactEmail(StringUtils.hasText(dto.getContactEmail())
                ? dto.getContactEmail().trim()
                : student.getUser().getEmail());
        request.setContactPhone(StringUtils.hasText(dto.getContactPhone())
                ? dto.getContactPhone().trim()
                : student.getUser().getPhone());
        request.setCreatedAt(now);
        request.setUpdatedAt(now);

        String routingExplanation = null;
        if (!Boolean.FALSE.equals(dto.getRunAiTriage())) {
            routingExplanation = enrichWithAiSafely(request, dto);
        }

        Department resolvedDepartment = request.getDepartment();
        lifecycleService.snapshotSlaAtCreation(request, resolvedDepartment);

        Staff assignedStaff = null;
        if (resolvedDepartment != null && request.getStaff() == null) {
            assignedStaff = resolveAvailableStaffForDepartment(resolvedDepartment.getId()).orElse(null);
            if (assignedStaff != null) {
                request.setStaff(assignedStaff);
                request.setStatus(SupportRequest.Status.IN_PROGRESS);
            } else {
                request.setStatus(SupportRequest.Status.ASSIGNED);
            }
        }

        SupportRequest saved = supportRequestRepository.save(request);
        if (!StringUtils.hasText(saved.getTicketCode())) {
            saved.setTicketCode(String.format("REQ-2026-%04d", saved.getId()));
            saved = supportRequestRepository.save(saved);
        }

        String actorName = actor != null ? actor.getName() : student.getUser().getName();
        String historyDesc;
        if (resolvedDepartment != null && assignedStaff != null && assignedStaff.getUser() != null) {
            historyDesc = String.format(
                    "Submitted by %s, routed to %s, and assigned to available staff member %s.",
                    actorName,
                    resolvedDepartment.getDepartmentName(),
                    assignedStaff.getUser().getName()
            );
        } else if (resolvedDepartment != null) {
            historyDesc = String.format(
                    "Submitted by %s and routed to %s (no available staff for automatic assignment).",
                    actorName,
                    resolvedDepartment.getDepartmentName()
            );
        } else if (StringUtils.hasText(routingExplanation)) {
            historyDesc = String.format("Submitted by %s for triage. %s", actorName, routingExplanation);
        } else {
            historyDesc = String.format("Submitted by %s for triage.", actorName);
        }

        activityService.recordHistory(
                saved,
                "Request Submitted",
                historyDesc,
                null,
                saved.getStatus().name(),
                actorName,
                historyDesc
        );

        if (assignedStaff != null && assignedStaff.getUser() != null) {
            activityService.notifyUser(
                    assignedStaff.getUser(),
                    saved,
                    String.format("Ticket %s Assigned to You", saved.getTicketCode()),
                    String.format("%s submitted \"%s\" in %s.",
                            student.getUser().getName(),
                            saved.getTitle(),
                            resolvedDepartment.getDepartmentName()),
                    Notification.NotificationType.REQUEST_ASSIGNED
            );
        }

        if (student.getUser() != null) {
            if (resolvedDepartment != null && assignedStaff != null && assignedStaff.getUser() != null) {
                activityService.notifyUser(
                        student.getUser(),
                        saved,
                        String.format("Request %s Assigned", saved.getTicketCode()),
                        String.format("Routed to %s and assigned to %s.",
                                resolvedDepartment.getDepartmentName(),
                                assignedStaff.getUser().getName()),
                        Notification.NotificationType.REQUEST_ASSIGNED
                );
            } else if (resolvedDepartment != null) {
                activityService.notifyUser(
                        student.getUser(),
                        saved,
                        String.format("Request %s Routed to %s", saved.getTicketCode(), resolvedDepartment.getDepartmentName()),
                        String.format("Your request was routed to %s and is awaiting an available staff member.",
                                resolvedDepartment.getDepartmentName()),
                        Notification.NotificationType.REQUEST_SUBMITTED
                );
            }
        }

        activityService.notifyAdmins(
                saved,
                String.format("New %s Support Request (%s)", saved.getPriority(), saved.getTicketCode()),
                String.format("%s submitted \"%s\"%s.",
                        student.getUser().getName(),
                        saved.getTitle(),
                        resolvedDepartment != null ? " for " + resolvedDepartment.getDepartmentName() : ""),
                Notification.NotificationType.REQUEST_SUBMITTED
        );

        return requestMapper.toDto(saved, actor);
    }

    @Override
    public SupportRequest getRequestById(Long id) {
        return supportRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found"));
    }

    @Override
    public SupportRequestResponseDTO getVisibleRequestById(Long id, User viewer) {
        SupportRequest request = getRequestById(id);
        assertCanAccessRequest(request, viewer);
        return requestMapper.toDto(request, viewer);
    }

    @Override
    public List<SupportRequest> getAllRequests() {
        return supportRequestRepository.findAll();
    }

    @Override
    public List<SupportRequestResponseDTO> getVisibleRequests(User viewer) {
        List<SupportRequest> rows;
        if (viewer.getRole() == User.Role.ADMIN) {
            rows = supportRequestRepository.findAllByOrderByCreatedAtDesc();
        } else if (viewer.getRole() == User.Role.STAFF) {
            Staff staff = staffRepository.findByUserId(viewer.getId()).orElse(null);
            if (staff != null && staff.getDepartment() != null) {
                rows = supportRequestRepository.findByDepartmentIdOrStaffIdOrderByCreatedAtDesc(
                        staff.getDepartment().getId(),
                        staff.getId()
                );
            } else if (staff != null) {
                rows = supportRequestRepository.findByStaffId(staff.getId());
            } else {
                rows = List.of();
            }
        } else {
            rows = supportRequestRepository.findByStudentUserIdOrderByCreatedAtDesc(viewer.getId());
        }
        return rows.stream().map(req -> requestMapper.toDto(req, viewer)).toList();
    }

    @Override
    public SupportRequest updateRequest(Long id, SupportRequest request) {
        SupportRequest existingRequest = getRequestById(id);
        if (request.getStudent() != null) {
            existingRequest.setStudent(request.getStudent());
        }
        if (request.getTitle() != null) {
            existingRequest.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            existingRequest.setDescription(request.getDescription());
        }
        if (request.getCategory() != null) {
            existingRequest.setCategory(request.getCategory());
        }
        if (request.getUrgency() != null) {
            existingRequest.setUrgency(request.getUrgency());
        }
        if (request.getPriority() != null) {
            existingRequest.setPriority(request.getPriority());
        }
        if (request.getStatus() != null) {
            existingRequest.setStatus(request.getStatus());
        }
        if (request.getDepartment() != null) {
            existingRequest.setDepartment(request.getDepartment());
        }
        if (request.getStaff() != null) {
            existingRequest.setStaff(request.getStaff());
        }
        if (request.getAiSummary() != null) {
            existingRequest.setAiSummary(request.getAiSummary());
        }
        existingRequest.setUpdatedAt(LocalDateTime.now());
        return supportRequestRepository.save(existingRequest);
    }

    @Override
    @Transactional
    public SupportRequestResponseDTO updateFromDto(Long id, SupportRequestDTO dto, User actor) {
        if (actor.getRole() == User.Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Students cannot edit triaged request fields");
        }
        SupportRequest existing = getRequestById(id);
        assertCanAccessRequest(existing, actor);

        if (StringUtils.hasText(dto.getTitle())) {
            existing.setTitle(dto.getTitle().trim());
        }
        if (StringUtils.hasText(dto.getDescription())) {
            existing.setDescription(dto.getDescription().trim());
        }
        if (StringUtils.hasText(dto.getCategory())) {
            existing.setCategory(dto.getCategory().trim());
        }
        if (StringUtils.hasText(dto.getPriority())) {
            existing.setPriority(dto.getPriority().trim().toUpperCase());
        }
        if (StringUtils.hasText(dto.getUrgency())) {
            existing.setUrgency(dto.getUrgency().trim().toUpperCase());
        }
        SupportRequest.Status prevStatus = existing.getStatus();
        if (StringUtils.hasText(dto.getStatus())) {
            existing.setStatus(SupportRequestMapper.parseStatus(dto.getStatus()));
        }
        if (dto.getDepartmentId() != null) {
            Department dept = departmentRepository.findById(dto.getDepartmentId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
            existing.setDepartment(dept);
        }
        LocalDateTime now = lifecycleService.nowUtc();
        SupportRequest.Status nextStatus = existing.getStatus();
        if (nextStatus != null && nextStatus != prevStatus) {
            if (lifecycleService.isActiveWorkOrResolutionTransition(nextStatus)) {
                lifecycleService.recordFirstResponseIfAbsent(existing, actor, now);
            }
            lifecycleService.recordStatusTransition(existing, prevStatus, nextStatus, actor, now);
        }
        existing.setUpdatedAt(now);
        SupportRequest saved = supportRequestRepository.save(existing);
        return requestMapper.toDto(saved, actor);
    }

    @Override
    @Transactional
    public SupportRequestResponseDTO updateStatus(Long id, RequestStatusUpdateDTO dto, User actor) {
        if (actor.getRole() == User.Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only staff or administrators can update request status");
        }
        SupportRequest request = getRequestById(id);
        assertCanAccessRequest(request, actor);

        SupportRequest.Status prevStatus = request.getStatus();
        SupportRequest.Status nextStatus = SupportRequestMapper.parseStatus(dto.getStatus());
        String remarks = dto.resolvedRemarks();
        LocalDateTime now = lifecycleService.nowUtc();

        request.setStatus(nextStatus);
        if (nextStatus == SupportRequest.Status.RESOLVED && StringUtils.hasText(remarks)) {
            request.setResolutionNote(remarks);
        }
        if (lifecycleService.isActiveWorkOrResolutionTransition(nextStatus)) {
            lifecycleService.recordFirstResponseIfAbsent(request, actor, now);
        }
        lifecycleService.recordStatusTransition(request, prevStatus, nextStatus, actor, now);
        request.setUpdatedAt(now);
        SupportRequest saved = supportRequestRepository.save(request);

        String frontendStatus = SupportRequestMapper.toFrontendStatus(nextStatus);
        String historyTitle = nextStatus == SupportRequest.Status.RESOLVED
                ? "Request Resolved"
                : "Status Updated to " + frontendStatus.replace("_", " ");
        String historyDesc = (nextStatus == SupportRequest.Status.RESOLVED && StringUtils.hasText(remarks))
                ? remarks
                : "Updated by " + actor.getName() + ".";

        activityService.recordHistory(
                saved,
                historyTitle,
                historyDesc,
                prevStatus != null ? prevStatus.name() : null,
                nextStatus.name(),
                actor.getName(),
                remarks
        );

        User studentUser = saved.getStudent() != null ? saved.getStudent().getUser() : null;
        if (studentUser != null) {
            String code = saved.getTicketCode() != null ? saved.getTicketCode() : ("#" + saved.getId());
            boolean isResolved = nextStatus == SupportRequest.Status.RESOLVED;
            activityService.notifyUser(
                    studentUser,
                    saved,
                    isResolved ? String.format("Request %s Resolved", code) : String.format("Request %s Status Updated", code),
                    isResolved
                            ? String.format("%s resolved \"%s\".", actor.getName(), saved.getTitle())
                            : String.format("%s changed status to %s.", actor.getName(), frontendStatus.replace("_", " ")),
                    isResolved ? Notification.NotificationType.REQUEST_RESOLVED : Notification.NotificationType.STATUS_UPDATED
            );
        }

        return requestMapper.toDto(saved, actor);
    }

    @Override
    @Transactional
    public SupportRequestResponseDTO updatePriority(Long id, String priority, User actor) {
        if (actor.getRole() == User.Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only staff or administrators can update request priority");
        }
        if (!StringUtils.hasText(priority)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Priority is required");
        }
        SupportRequest request = getRequestById(id);
        assertCanAccessRequest(request, actor);

        String normalized = priority.trim().toUpperCase();
        request.setPriority(normalized);
        request.setUpdatedAt(lifecycleService.nowUtc());
        SupportRequest saved = supportRequestRepository.save(request);

        activityService.recordHistory(
                saved,
                "Priority Updated to " + normalized,
                "Priority adjusted by " + actor.getName() + ".",
                saved.getStatus() != null ? saved.getStatus().name() : null,
                saved.getStatus() != null ? saved.getStatus().name() : null,
                actor.getName(),
                "Priority adjusted to " + normalized
        );

        return requestMapper.toDto(saved, actor);
    }

    @Override
    @Transactional
    public RequestCommentDTO addComment(Long id, RequestCommentCreateDTO dto, User actor) {
        if (!StringUtils.hasText(dto.getText())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment text must not be blank");
        }
        SupportRequest request = getRequestById(id);
        assertCanAccessRequest(request, actor);

        boolean internal = actor.getRole() != User.Role.STUDENT && Boolean.TRUE.equals(dto.getIsInternal());

        LocalDateTime now = lifecycleService.nowUtc();
        RequestComment comment = new RequestComment();
        comment.setSupportRequest(request);
        comment.setAuthor(actor);
        comment.setAuthorName(actor.getName());
        comment.setAuthorRole(actor.getRole());
        comment.setText(dto.getText().trim());
        comment.setIsInternal(internal);
        comment.setCreatedAt(now);

        RequestComment savedComment = commentRepository.save(comment);
        if (!internal) {
            lifecycleService.recordFirstResponseIfAbsent(request, actor, now);
        }
        request.setUpdatedAt(now);
        supportRequestRepository.save(request);

        activityService.recordHistory(
                request,
                internal ? "Internal Note Added" : "Comment Posted",
                actor.getName() + (internal ? " added an internal note." : " added a reply."),
                request.getStatus() != null ? request.getStatus().name() : null,
                request.getStatus() != null ? request.getStatus().name() : null,
                actor.getName(),
                internal ? "Internal note" : "Public reply"
        );

        User studentUser = request.getStudent() != null ? request.getStudent().getUser() : null;
        if (!internal && studentUser != null && actor.getRole() != User.Role.STUDENT) {
            String code = request.getTicketCode() != null ? request.getTicketCode() : ("#" + request.getId());
            activityService.notifyUser(
                    studentUser,
                    request,
                    "New Reply on " + code,
                    actor.getName() + " posted an update on your request.",
                    Notification.NotificationType.STATUS_UPDATED
            );
        }

        return RequestCommentDTO.from(savedComment);
    }

    @Override
    public List<RequestHistoryDTO> getHistory(Long id, User viewer) {
        SupportRequest request = getRequestById(id);
        assertCanAccessRequest(request, viewer);
        boolean hideInternal = viewer != null && viewer.getRole() == User.Role.STUDENT;
        return historyRepository.findBySupportRequestIdOrderByUpdatedAtAsc(id)
                .stream()
                .filter(h -> !hideInternal || !SupportRequestMapper.isInternalHistoryEntry(h.getTitle(), h.getRemarks()))
                .map(RequestHistoryDTO::from)
                .toList();
    }

    @Override
    @Transactional
    public RequestAttachmentDTO addAttachment(Long id, MultipartFile file, User actor) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attachment file must not be empty");
        }
        if (file.getSize() > MAX_ATTACHMENT_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attachment exceeds 10 MB limit");
        }

        SupportRequest request = getRequestById(id);
        assertCanAccessRequest(request, actor);

        String rawName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "attachment.bin";
        String cleaned = StringUtils.cleanPath(rawName).replace('\\', '/');
        int lastSlash = cleaned.lastIndexOf('/');
        String baseName = lastSlash >= 0 ? cleaned.substring(lastSlash + 1) : cleaned;
        String cleanName = baseName.replaceAll("[^A-Za-z0-9._-]", "_");
        if (!StringUtils.hasText(cleanName) || cleanName.contains("..")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid attachment filename");
        }
        String normalizedContentType = file.getContentType() != null
                ? file.getContentType().trim().toLowerCase(Locale.ROOT)
                : "";
        if (!ALLOWED_ATTACHMENT_CONTENT_TYPES.contains(normalizedContentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported attachment content type");
        }
        int extDot = cleanName.lastIndexOf('.');
        String ext = extDot >= 0 && extDot < cleanName.length() - 1
                ? cleanName.substring(extDot + 1).toLowerCase(Locale.ROOT)
                : "";
        if (!ALLOWED_ATTACHMENT_EXTENSIONS.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported attachment file extension");
        }

        String storedName = UUID.randomUUID() + "_" + cleanName;
        try {
            Files.createDirectories(storageRoot);
            Path target = storageRoot.resolve(storedName).normalize();
            if (!target.startsWith(storageRoot)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid attachment path");
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store attachment", ex);
        }

        RequestAttachment attachment = new RequestAttachment();
        attachment.setSupportRequest(request);
        attachment.setFileName(cleanName);
        attachment.setStoredFileName(storedName);
        attachment.setContentType(file.getContentType());
        attachment.setSizeBytes(file.getSize());
        attachment.setSizeLabel(formatSizeLabel(file.getSize()));
        attachment.setUploadedBy(actor);
        attachment.setCreatedAt(lifecycleService.nowUtc());

        return RequestAttachmentDTO.from(attachmentRepository.save(attachment));
    }

    @Override
    public AttachmentDownload loadAttachment(Long id, Long attachmentId, User viewer) {
        SupportRequest request = getRequestById(id);
        assertCanAccessRequest(request, viewer);

        RequestAttachment attachment = attachmentRepository.findByIdAndSupportRequestId(attachmentId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attachment not found"));

        Path filePath = storageRoot.resolve(attachment.getStoredFileName()).normalize();
        if (!filePath.startsWith(storageRoot) || !Files.exists(filePath)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Attachment file not found on storage");
        }

        try {
            Resource resource = new UrlResource(filePath.toUri());
            return new AttachmentDownload(attachment, resource);
        } catch (MalformedURLException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read attachment", ex);
        }
    }

    @Override
    public void deleteRequest(Long id) {
        SupportRequest request = getRequestById(id);
        supportRequestRepository.delete(request);
    }
    public void assertCanAccessRequest(SupportRequest request, User viewer) {
        if (viewer == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (viewer.getRole() == User.Role.ADMIN) {
            return;
        }
        if (viewer.getRole() == User.Role.STUDENT) {
            Long ownerUserId = request.getStudent() != null && request.getStudent().getUser() != null
                    ? request.getStudent().getUser().getId()
                    : null;
            if (!viewer.getId().equals(ownerUserId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to access this request");
            }
            return;
        }
        if (viewer.getRole() == User.Role.STAFF) {
            Staff staff = staffRepository.findByUserId(viewer.getId()).orElse(null);
            boolean assignedToStaff = staff != null
                    && request.getStaff() != null
                    && staff.getId().equals(request.getStaff().getId());
            boolean inStaffDepartment = staff != null
                    && staff.getDepartment() != null
                    && request.getDepartment() != null
                    && staff.getDepartment().getId().equals(request.getDepartment().getId());
            if (!assignedToStaff && !inStaffDepartment) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Request belongs to a different staff queue");
            }
        }
    }

    private Student resolveStudentForCreation(SupportRequestDTO dto, User actor) {
        if (actor != null && actor.getRole() == User.Role.ADMIN && dto.getStudentId() != null) {
            return studentRepository.findByUserId(dto.getStudentId())
                    .or(() -> studentRepository.findById(dto.getStudentId()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        }

        if (actor == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        return studentRepository.findByUserId(actor.getId())
                .orElseGet(() -> {
                    User persistedUser = userRepository.findById(actor.getId())
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
                    Student created = new Student();
                    created.setUser(persistedUser);
                    created.setStudentId("STU-" + String.format("%04d", persistedUser.getId()));
                    return studentRepository.save(created);
                });
    }

    private String enrichWithAiSafely(SupportRequest request, SupportRequestDTO dto) {
        try {
            Map<String, Object> aiResult = aiService.analyzeRequest(
                    request.getDescription(),
                    request.getTitle(),
                    null
            );
            if (aiResult == null || aiResult.isEmpty()) {
                return null;
            }
            if (aiResult.get("summary") instanceof String summary && StringUtils.hasText(summary)) {
                request.setAiSummary(summary.trim());
            }
            if (aiResult.get("suggested_department") instanceof String deptName && StringUtils.hasText(deptName)) {
                request.setAiSuggestedDepartment(deptName.trim());
            }
            if (aiResult.get("reason") instanceof String reason && StringUtils.hasText(reason)) {
                request.setAiReason(reason.trim());
            }
            if (aiResult.get("risk_level") instanceof String riskLevel && StringUtils.hasText(riskLevel)) {
                request.setRiskLevel(riskLevel.trim().toUpperCase());
            }
            if (aiResult.get("escalation_required") instanceof Boolean escalated) {
                request.setEscalationRequired(escalated);
            }
            if (!StringUtils.hasText(dto.getCategory()) && aiResult.get("category") instanceof String aiCategory) {
                request.setCategory(aiCategory.trim());
            }
            if (!StringUtils.hasText(dto.getPriority()) && aiResult.get("priority") instanceof String aiPriority) {
                request.setPriority(aiPriority.trim().toUpperCase());
            }
            if (!StringUtils.hasText(dto.getUrgency()) && aiResult.get("urgency") instanceof String aiUrgency) {
                request.setUrgency(aiUrgency.trim().toUpperCase());
            }

            if (request.getDepartment() == null && StringUtils.hasText(request.getAiSuggestedDepartment())) {
                DepartmentMatchingService matcher = departmentMatchingService != null
                        ? departmentMatchingService
                        : new DepartmentMatchingService(departmentRepository);
                DepartmentMatchingService.MatchResult matchResult =
                        matcher.matchActiveDepartment(request.getAiSuggestedDepartment());
                if (matchResult.department().isPresent()) {
                    request.setDepartment(matchResult.department().get());
                    request.setStatus(SupportRequest.Status.ASSIGNED);
                } else if (StringUtils.hasText(matchResult.explanation())) {
                    String existingReason = request.getAiReason();
                    request.setAiReason(StringUtils.hasText(existingReason)
                            ? existingReason + " " + matchResult.explanation()
                            : matchResult.explanation());
                }
                return matchResult.explanation();
            }
        } catch (Exception ex) {
            log.warn("AI triage skipped for request '{}': {}", request.getTitle(), ex.getMessage());
        }
        return null;
    }

    private java.util.Optional<Staff> resolveAvailableStaffForDepartment(Long departmentId) {
        if (departmentId == null) {
            return java.util.Optional.empty();
        }
        if (routingService != null) {
            return routingService.reserveLeastLoadedAvailableStaffForRequest(departmentId);
        }
        List<SupportRequest.Status> terminal = List.of(
                SupportRequest.Status.RESOLVED,
                SupportRequest.Status.CLOSED
        );
        return staffRepository.findByDepartmentIdAndAvailableTrue(departmentId).stream()
                .filter(s -> s.getUser() == null || !Boolean.FALSE.equals(s.getUser().getActive()))
                .min(java.util.Comparator
                        .comparingLong((Staff s) -> supportRequestRepository.countByStaffIdAndStatusNotIn(s.getId(), terminal))
                        .thenComparing(Staff::getId));
    }

    private static String formatSizeLabel(long sizeBytes) {
        if (sizeBytes >= 1024L * 1024L) {
            return String.format("%.1f MB", sizeBytes / (1024.0 * 1024.0));
        }
        return Math.max(1L, Math.round(sizeBytes / 1024.0)) + " KB";
    }
}
