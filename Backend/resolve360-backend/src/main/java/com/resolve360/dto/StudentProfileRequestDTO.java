package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Permitted enrollment fields for student self-service profile creation and updates.
 * Intentionally excludes userId, id, and role so callers cannot bind ownership or privileges.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class StudentProfileRequestDTO {

    private String studentId;
    private String course;
    private String department;
    private Integer year;
    private String yearOfStudy;
    private String section;
    private String location;
}
