package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class StaffResponseDTO {

    private Long id;
    private Long userId;
    private String name;
    private String email;
    private String phone;
    private Long departmentId;
    private String departmentName;
    private String employeeId;
    private String designation;
    private Boolean available;
    private Boolean active;
    private Long assignedWorkload;

    public StaffResponseDTO(
            Long id,
            Long userId,
            String name,
            String email,
            String phone,
            Long departmentId,
            String departmentName,
            String employeeId,
            String designation,
            Boolean available
    ) {
        this(id, userId, name, email, phone, departmentId, departmentName, employeeId, designation, available, Boolean.TRUE, 0L);
    }

    public StaffResponseDTO(
            Long id,
            Long userId,
            String name,
            String email,
            String phone,
            Long departmentId,
            String departmentName,
            String employeeId,
            String designation,
            Boolean available,
            Boolean active
    ) {
        this(id, userId, name, email, phone, departmentId, departmentName, employeeId, designation, available, active, 0L);
    }
}
