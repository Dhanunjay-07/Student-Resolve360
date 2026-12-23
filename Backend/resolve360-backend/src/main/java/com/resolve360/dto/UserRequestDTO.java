package com.resolve360.dto;

import com.resolve360.model.User;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRequestDTO {

    private String name;
    private String email;
    private String password;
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

    public UserRequestDTO(String name, String email, String password, String phone, User.Role role) {
        this.name = name;
        this.email = email;
        this.password = password;
        this.phone = phone;
        this.role = role;
    }

    public User toEntity() {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(password);
        user.setPhone(phone);
        user.setRole(role);
        user.setActive(active != null ? active : Boolean.TRUE);
        return user;
    }
}
