package com.resolve360.controller;

import com.resolve360.dto.UserRequestDTO;
import com.resolve360.dto.UserResponseDTO;
import com.resolve360.model.User;
import com.resolve360.security.SupabaseAuthClient;
import com.resolve360.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final SupabaseAuthClient supabaseAuthClient;

    public UserController(UserService userService, SupabaseAuthClient supabaseAuthClient) {
        this.userService = userService;
        this.supabaseAuthClient = supabaseAuthClient;
    }

    @PostMapping
    public ResponseEntity<UserResponseDTO> createUser(@RequestBody UserRequestDTO request) {
        userService.validateBeforeProvisioning(request);
        User createdUser = supabaseAuthClient.createAdminProvisionedUser(
                request.getName(),
                request.getEmail(),
                request.getPassword(),
                request.getPhone(),
                request.getRole()
        );
        if (createdUser != null && createdUser.getId() != null && hasExtendedProfileFields(request)) {
            try {
                return ResponseEntity.status(HttpStatus.CREATED)
                        .body(userService.updateUserProfile(createdUser.getId(), request));
            } catch (RuntimeException ex) {
                try {
                    if (createdUser.getAuthUserId() != null) {
                        supabaseAuthClient.deleteAuthUser(createdUser.getAuthUserId());
                    }
                    userService.deleteUser(createdUser.getId());
                } catch (RuntimeException ignored) {
                    // Preserve original error
                }
                throw ex;
            }
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponseDTO.from(createdUser));
    }

    private boolean hasExtendedProfileFields(UserRequestDTO request) {
        return request.getDepartmentId() != null
                || request.getAvailable() != null
                || hasText(request.getStudentId())
                || hasText(request.getStaffId())
                || hasText(request.getJobTitle())
                || hasText(request.getProgram())
                || hasText(request.getDepartmentName())
                || hasText(request.getYearOfStudy())
                || hasText(request.getLocation())
                || hasText(request.getOffice());
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponseDTO> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUserProfileById(id));
    }

    @GetMapping("/by-email")
    public ResponseEntity<UserResponseDTO> getUserByEmail(@RequestParam String email) {
        return ResponseEntity.ok(userService.getUserProfileByEmail(email));
    }

    @GetMapping
    public ResponseEntity<List<UserResponseDTO>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUserProfiles());
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserResponseDTO> updateUser(
            @PathVariable Long id,
            @RequestBody UserRequestDTO request
    ) {
        return ResponseEntity.ok(userService.updateUserProfile(id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<UserResponseDTO> updateUserStatus(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body
    ) {
        boolean active = Boolean.TRUE.equals(body.get("active"));
        return ResponseEntity.ok(userService.updateUserStatus(id, active));
    }

    @PostMapping("/{id}/resend-activation")
    public ResponseEntity<UserResponseDTO> resendActivation(@PathVariable Long id) {
        return ResponseEntity.ok(userService.resendStaffActivation(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        User existing = userService.getUserById(id);
        userService.deleteUser(id);
        if (existing.getAuthUserId() != null) {
            supabaseAuthClient.deleteAuthUser(existing.getAuthUserId());
        }
        return ResponseEntity.noContent().build();
    }
}
