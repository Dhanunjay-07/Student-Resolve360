package com.resolve360.dto;

import com.resolve360.model.Department;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentResponseDTO {

    private Long id;
    private String code;
    private String name;
    private String departmentName;
    private String description;
    private String email;
    private String contactEmail;
    private String contactNumber;
    private String location;
    private Integer slaHours;
    private Boolean active;
    private LocalDateTime createdAt;

    public static DepartmentResponseDTO from(Department dept) {
        return new DepartmentResponseDTO(
                dept.getId(),
                dept.getCode(),
                dept.getDepartmentName(),
                dept.getDepartmentName(),
                dept.getDescription(),
                dept.getContactEmail(),
                dept.getContactEmail(),
                dept.getContactNumber(),
                dept.getLocation(),
                dept.getSlaHours() != null ? dept.getSlaHours() : 24,
                dept.getActive() != null ? dept.getActive() : Boolean.TRUE,
                dept.getCreatedAt()
        );
    }
}
