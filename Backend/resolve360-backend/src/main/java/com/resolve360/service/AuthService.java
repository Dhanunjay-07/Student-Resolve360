package com.resolve360.service;

import com.resolve360.dto.AuthResponseDTO;
import com.resolve360.dto.RegisterRequestDTO;
import com.resolve360.dto.UserRequestDTO;
import com.resolve360.dto.UserResponseDTO;
import com.resolve360.model.User;

public interface AuthService {

    AuthResponseDTO registerStudent(RegisterRequestDTO request);

    AuthResponseDTO login(String email, String password);

    void logout(String accessToken);

    UserResponseDTO getProfile(User user);

    UserResponseDTO updateProfile(User user, UserRequestDTO updates);
}
