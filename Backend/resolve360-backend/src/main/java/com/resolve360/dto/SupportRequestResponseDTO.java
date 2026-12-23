package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SupportRequestResponseDTO {

    private Long id;
    private String ticketCode;
    private Long studentId;
    private Long studentProfileId;
    private String studentName;
    private String studentNumber;
    private String title;
    private String description;
    private String category;
    private String urgency;
    private String priority;
    private String status;
    private String backendStatus;
    private Long departmentId;
    private String departmentName;
    private Long staffId;
    private Long assignedStaffId;
    private String staffName;
    private String assignedStaffName;
    private String contactEmail;
    private String contactPhone;
    private String aiSummary;
    private String aiSuggestedDepartment;
    private String aiReason;
    private String riskLevel;
    private Boolean escalationRequired;
    private String resolutionNote;
    private List<RequestAttachmentDTO> attachments;
    private List<RequestCommentDTO> comments;
    private List<RequestHistoryDTO> history;
    private LocalDateTime createdAt;
    private LocalDateTime firstRespondedAt;
    private LocalDateTime resolvedAt;
    private Integer slaTargetHours;
    private LocalDateTime slaDueAt;
    private LocalDateTime updatedAt;
}
