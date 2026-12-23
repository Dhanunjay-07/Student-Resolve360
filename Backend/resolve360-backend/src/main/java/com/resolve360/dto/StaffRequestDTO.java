package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StaffRequestDTO {

    private Long userId;
    private Long departmentId;
    private String employeeId;
    private String designation;
    private Boolean available;
}
