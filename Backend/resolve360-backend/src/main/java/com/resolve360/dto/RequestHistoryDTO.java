package com.resolve360.dto;

import com.resolve360.model.RequestHistory;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestHistoryDTO {

    private Long id;
    private String title;
    private String description;
    private String actorName;
    private String previousStatus;
    private String newStatus;
    private String remarks;
    private String departmentName;
    private LocalDateTime timestamp;
    private LocalDateTime updatedAt;

    public static RequestHistoryDTO from(RequestHistory history) {
        String resolvedTitle = history.getTitle();
        if (resolvedTitle == null || resolvedTitle.isBlank()) {
            resolvedTitle = history.getNewStatus() != null
                    ? "Status: " + history.getNewStatus()
                    : "Activity Logged";
        }
        String resolvedDesc = history.getDescription();
        if (resolvedDesc == null || resolvedDesc.isBlank()) {
            resolvedDesc = history.getRemarks() != null ? history.getRemarks() : "";
        }
        return new RequestHistoryDTO(
                history.getId(),
                resolvedTitle,
                resolvedDesc,
                history.getUpdatedBy(),
                history.getPreviousStatus(),
                history.getNewStatus(),
                history.getRemarks(),
                history.getDepartmentName(),
                history.getUpdatedAt(),
                history.getUpdatedAt()
        );
    }
}
