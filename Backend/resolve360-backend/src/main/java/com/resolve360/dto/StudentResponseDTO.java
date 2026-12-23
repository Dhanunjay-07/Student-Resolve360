package com.resolve360.dto;

import com.resolve360.model.Student;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class StudentResponseDTO {

    private Long id;
    private Long userId;
    private String name;
    private String email;
    private String phone;
    private String studentId;
    private String course;
    private String department;
    private Integer year;
    private String yearOfStudy;
    private String section;
    private String location;

    public static StudentResponseDTO from(Student student) {
        if (student == null) {
            return null;
        }
        return new StudentResponseDTO(
                student.getId(),
                student.getUser() != null ? student.getUser().getId() : null,
                student.getUser() != null ? student.getUser().getName() : null,
                student.getUser() != null ? student.getUser().getEmail() : null,
                student.getUser() != null ? student.getUser().getPhone() : null,
                student.getStudentId(),
                student.getCourse(),
                student.getDepartment(),
                student.getYear(),
                student.getYearOfStudy(),
                student.getSection(),
                student.getLocation()
        );
    }
}
