package com.resolve360.dto;

import com.resolve360.model.User;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegisterRequestDTO {

    private String name;
    private String email;
    private String password;
    private String phone;
    private String studentId;
    private String program;
    private String departmentName;
    private Integer year;
    private String yearOfStudy;
    private String section;
    private String location;

    public RegisterRequestDTO(String name, String email, String password, String phone) {
        this.name = name;
        this.email = email;
        this.password = password;
        this.phone = phone;
    }

    public User toEntity() {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(password);
        user.setPhone(phone);
        user.setActive(true);
        return user;
    }
}
