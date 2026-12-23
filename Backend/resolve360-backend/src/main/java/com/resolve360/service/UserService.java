package com.resolve360.service;

import com.resolve360.dto.UserRequestDTO;
import com.resolve360.dto.UserResponseDTO;
import com.resolve360.model.User;

import java.util.List;

public interface UserService {

    User createUser(User user);

    void validateBeforeProvisioning(UserRequestDTO request);

    UserResponseDTO createUserProfile(UserRequestDTO request);

    User getUserById(Long id);

    UserResponseDTO getUserProfileById(Long id);

    User getUserByEmail(String email);

    UserResponseDTO getUserProfileByEmail(String email);

    List<User> getAllUsers();

    List<UserResponseDTO> getAllUserProfiles();

    User updateUser(Long id, User user);

    UserResponseDTO updateUserProfile(Long id, UserRequestDTO request);

    UserResponseDTO updateUserStatus(Long id, boolean active);

    UserResponseDTO resendStaffActivation(Long id);

    void deleteUser(Long id);
}
