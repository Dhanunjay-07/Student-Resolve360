package com.resolve360.service;

import com.resolve360.dto.RequestAttachmentDTO;
import com.resolve360.dto.RequestCommentDTO;
import com.resolve360.dto.RequestHistoryDTO;
import com.resolve360.dto.SupportRequestResponseDTO;
import com.resolve360.model.Department;
import com.resolve360.model.RequestComment;
import com.resolve360.model.Staff;
import com.resolve360.model.Student;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import com.resolve360.repository.RequestAttachmentRepository;
import com.resolve360.repository.RequestCommentRepository;
import com.resolve360.repository.RequestHistoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Component
public class SupportRequestMapper {

    private final RequestCommentRepository commentRepository;
    private final RequestHistoryRepository historyRepository;
    private final RequestAttachmentRepository attachmentRepository;

    public SupportRequestMapper(
            RequestCommentRepository commentRepository,
            RequestHistoryRepository historyRepository,
            RequestAttachmentRepository attachmentRepository
    ) {
        this.commentRepository = commentRepository;
        this.historyRepository = historyRepository;
        this.attachmentRepository = attachmentRepository;
    }

    public SupportRequestResponseDTO toDto(SupportRequest req, User viewer) {
        Student student = req.getStudent();
        User studentUser = student != null ? student.getUser() : null;
        Department dept = req.getDepartment();
        Staff staff = req.getStaff();
        User staffUser = staff != null ? staff.getUser() : null;

        boolean hideInternal = viewer != null && viewer.getRole() == User.Role.STUDENT;
        List<RequestCommentDTO> comments = commentRepository
                .findBySupportRequestIdOrderByCreatedAtAsc(req.getId())
                .stream()
                .filter(c -> !hideInternal || !Boolean.TRUE.equals(c.getIsInternal()))
                .map(RequestCommentDTO::from)
                .toList();

        List<RequestHistoryDTO> history = historyRepository
                .findBySupportRequestIdOrderByUpdatedAtAsc(req.getId())
                .stream()
                .filter(h -> !hideInternal || !isInternalHistoryEntry(h.getTitle(), h.getRemarks()))
                .map(RequestHistoryDTO::from)
                .toList();

        List<RequestAttachmentDTO> attachments = attachmentRepository
                .findBySupportRequestIdOrderByCreatedAtAsc(req.getId())
                .stream()
                .map(RequestAttachmentDTO::from)
                .toList();

        String ticketCode = req.getTicketCode() != null
                ? req.getTicketCode()
                : String.format("REQ-2026-%04d", req.getId());

        Long studentUserId = studentUser != null ? studentUser.getId() : null;
        Long assignedStaffUserId = staffUser != null ? staffUser.getId() : null;
        String assignedStaffName = staffUser != null ? staffUser.getName() : null;

        return new SupportRequestResponseDTO(
                req.getId(),
                ticketCode,
                studentUserId,
                student != null ? student.getId() : null,
                studentUser != null ? studentUser.getName() : null,
                student != null ? student.getStudentId() : null,
                req.getTitle(),
                req.getDescription(),
                req.getCategory(),
                req.getUrgency(),
                req.getPriority(),
                toFrontendStatus(req.getStatus()),
                req.getStatus() != null ? req.getStatus().name() : null,
                dept != null ? dept.getId() : null,
                dept != null ? dept.getDepartmentName() : null,
                staff != null ? staff.getId() : null,
                assignedStaffUserId,
                assignedStaffName,
                assignedStaffName,
                req.getContactEmail(),
                req.getContactPhone(),
                req.getAiSummary(),
                req.getAiSuggestedDepartment(),
                hideInternal ? null : req.getAiReason(),
                hideInternal ? null : req.getRiskLevel(),
                hideInternal ? null : req.getEscalationRequired(),
                req.getResolutionNote(),
                attachments,
                comments,
                history,
                req.getCreatedAt(),
                req.getFirstRespondedAt(),
                req.getResolvedAt(),
                req.getSlaTargetHours(),
                req.getSlaDueAt(),
                req.getUpdatedAt()
        );
    }

    public static boolean isInternalHistoryEntry(String title, String remarks) {
        return "Internal Note Added".equalsIgnoreCase(title)
                || "Internal note".equalsIgnoreCase(remarks);
    }

    public static String toFrontendStatus(SupportRequest.Status status) {
        if (status == null) {
            return "OPEN";
        }
        return switch (status) {
            case SUBMITTED, ANALYZING, ASSIGNED, ESCALATED -> "OPEN";
            case WAITING -> "PENDING";
            case IN_PROGRESS -> "IN_PROGRESS";
            case RESOLVED, CLOSED -> "RESOLVED";
        };
    }

    public static SupportRequest.Status parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status is required");
        }
        String normalized = raw.trim().toUpperCase();
        if ("OPEN".equals(normalized)) {
            return SupportRequest.Status.SUBMITTED;
        }
        if ("PENDING".equals(normalized)) {
            return SupportRequest.Status.WAITING;
        }
        try {
            return SupportRequest.Status.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported request status: " + raw);
        }
    }
}
