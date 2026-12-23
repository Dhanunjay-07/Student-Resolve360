package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentInitializationResponseDTO {

    private int createdCount;
    private int skippedCount;
    private int totalDefaultCount;
    private List<DepartmentResponseDTO> createdDepartments;
    private List<DepartmentResponseDTO> existingDepartments;
    private List<DepartmentResponseDTO> departments;
    private String message;
}
