package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SupportRequestDTO {

    private Long studentId;
    private String title;
    private String description;
    private String category;
    private String urgency;
    private String priority;
    private Long departmentId;
    private String status;
    private String contactEmail;
    private String contactPhone;
    private Boolean runAiTriage;
}
