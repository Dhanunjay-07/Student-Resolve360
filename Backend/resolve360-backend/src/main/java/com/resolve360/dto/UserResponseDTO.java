package com.resolve360.dto;

import com.resolve360.model.Staff;
import com.resolve360.model.Student;
import com.resolve360.model.User;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserResponseDTO {

    private Long id;
    private UUID authUserId;
    private String name;
    private String email;
    private String phone;
    private User.Role role;
    private Boolean active;
    private Long departmentId;
    private String departmentName;
    private String studentId;
    private String staffId;
    private String jobTitle;
    private String program;
    private String yearOfStudy;
    private String location;
    private String office;
    private Boolean available;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime joinedAt;
    private Boolean activationPending;

    public UserResponseDTO(
            Long id,
            UUID authUserId,
            String name,
            String email,
            String phone,
            User.Role role,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        this.id = id;
        this.authUserId = authUserId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.active = true;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.joinedAt = createdAt;
        this.activationPending = false;
    }

    public UserResponseDTO(
            Long id,
            String name,
            String email,
            String phone,
            User.Role role,
            LocalDateTime createdAt
    ) {
        this(id, null, name, email, phone, role, createdAt, createdAt);
    }

    public static UserResponseDTO from(User user) {
        return from(user, null, null);
    }

    public static UserResponseDTO from(User user, Student student, Staff staff) {
        UserResponseDTO dto = new UserResponseDTO(
                user.getId(),
                user.getAuthUserId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
        dto.setActive(user.getActive() != null ? user.getActive() : Boolean.TRUE);
        dto.setJoinedAt(user.getCreatedAt());
        dto.setActivationPending(false);

        if (student != null) {
            dto.setStudentId(student.getStudentId());
            dto.setProgram(student.getCourse());
            dto.setDepartmentName(student.getDepartment());
            dto.setYearOfStudy(student.getYearOfStudy());
            dto.setLocation(student.getLocation());
        }

        if (staff != null) {
            dto.setStaffId(staff.getEmployeeId());
            dto.setJobTitle(staff.getDesignation());
            dto.setOffice(staff.getOffice());
            dto.setAvailable(staff.getAvailable());
            if (staff.getDepartment() != null) {
                dto.setDepartmentId(staff.getDepartment().getId());
                dto.setDepartmentName(staff.getDepartment().getDepartmentName());
            }
        }
        return dto;
    }
}
