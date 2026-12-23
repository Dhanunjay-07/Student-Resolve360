package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestStatusUpdateDTO {

    private String status;
    private String remarks;
    private String resolutionNote;

    public String resolvedRemarks() {
        if (resolutionNote != null && !resolutionNote.isBlank()) {
            return resolutionNote.trim();
        }
        return remarks != null ? remarks.trim() : null;
    }
}
