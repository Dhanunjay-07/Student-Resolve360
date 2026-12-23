package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StudentRequestDTO {

    private Long userId;
    private String studentId;
    private String course;
    private String department;
    private Integer year;
    private String section;
}
