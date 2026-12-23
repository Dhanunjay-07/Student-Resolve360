package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentRequestDTO {

    private String departmentName;
    private String name;
    private String code;
    private String description;
    private String contactEmail;
    private String email;
    private String contactNumber;
    private String location;
    private Integer slaHours;
    private Boolean active;

    public String resolvedName() {
        if (departmentName != null && !departmentName.isBlank()) {
            return departmentName.trim();
        }
        return name != null ? name.trim() : null;
    }

    public String resolvedEmail() {
        if (contactEmail != null && !contactEmail.isBlank()) {
            return contactEmail.trim();
        }
        return email != null ? email.trim() : null;
    }
}
