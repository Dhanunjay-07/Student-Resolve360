package com.resolve360.service;

import com.resolve360.dto.AuthResponseDTO;
import com.resolve360.dto.RegisterRequestDTO;
import com.resolve360.dto.UserRequestDTO;
import com.resolve360.dto.UserResponseDTO;
import com.resolve360.model.Staff;
import com.resolve360.model.Student;
import com.resolve360.model.User;
import com.resolve360.repository.DepartmentRepository;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.repository.StaffRepository;
import com.resolve360.repository.StudentRepository;
import com.resolve360.repository.UserRepository;
import com.resolve360.security.SupabaseAuthClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

@Service
public class AuthServiceImpl implements AuthService {

    private final SupabaseAuthClient supabaseAuthClient;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private ProfileRepository profileRepository;

    @Autowired(required = false)
    private StudentRepository studentRepository;

    @Autowired(required = false)
    private StaffRepository staffRepository;

    @Autowired(required = false)
    private DepartmentRepository departmentRepository;

    public AuthServiceImpl(SupabaseAuthClient supabaseAuthClient) {
        this.supabaseAuthClient = supabaseAuthClient;
    }

    @Override
    public AuthResponseDTO registerStudent(RegisterRequestDTO request) {
        return supabaseAuthClient.signUpPublicStudent(
                request.getName(),
                request.getEmail(),
                request.getPassword(),
                request.getPhone()
        );
    }

    @Override
    public AuthResponseDTO login(String email, String password) {
        return supabaseAuthClient.signInWithPassword(email, password);
    }

    @Override
    public void logout(String accessToken) {
        supabaseAuthClient.signOut(accessToken);
    }

    @Override
    public UserResponseDTO getProfile(User user) {
        if (user == null || user.getId() == null || userRepository == null || !userRepository.existsById(user.getId())) {
            return UserResponseDTO.from(user);
        }
        Student student = studentRepository != null
                ? studentRepository.findByUserId(user.getId()).orElse(null)
                : null;
        Staff staff = staffRepository != null
                ? staffRepository.findByUserId(user.getId()).orElse(null)
                : null;
        return UserResponseDTO.from(user, student, staff);
    }

    @Override
    @Transactional
    public UserResponseDTO updateProfile(User user, UserRequestDTO updates) {
        if (userRepository == null) {
            return UserResponseDTO.from(user);
        }
        if (StringUtils.hasText(updates.getName())) {
            user.setName(updates.getName().trim());
        }
        if (StringUtils.hasText(updates.getPhone())) {
            user.setPhone(updates.getPhone().trim());
        }
        user.setUpdatedAt(LocalDateTime.now());
        User saved = userRepository.save(user);

        if (saved.getAuthUserId() != null && profileRepository != null) {
            profileRepository.findById(saved.getAuthUserId()).ifPresent(profile -> {
                profile.setName(saved.getName());
                profile.setPhone(saved.getPhone());
                profile.setUpdatedAt(LocalDateTime.now());
                profileRepository.save(profile);
            });
        }

        if (saved.getRole() == User.Role.STUDENT && studentRepository != null) {
            Student student = studentRepository.findByUserId(saved.getId()).orElseGet(() -> {
                Student s = new Student();
                s.setUser(saved);
                return s;
            });
            if (StringUtils.hasText(updates.getProgram())) {
                student.setCourse(updates.getProgram().trim());
            }
            if (StringUtils.hasText(updates.getDepartmentName())) {
                student.setDepartment(updates.getDepartmentName().trim());
            }
            if (StringUtils.hasText(updates.getYearOfStudy())) {
                student.setYearOfStudy(updates.getYearOfStudy().trim());
            }
            if (StringUtils.hasText(updates.getLocation())) {
                student.setLocation(updates.getLocation().trim());
            }
            studentRepository.save(student);
        } else if ((saved.getRole() == User.Role.STAFF || saved.getRole() == User.Role.ADMIN)
                && staffRepository != null) {
            Staff staff = staffRepository.findByUserId(saved.getId()).orElse(null);
            if (staff != null) {
                if (StringUtils.hasText(updates.getJobTitle())) {
                    staff.setDesignation(updates.getJobTitle().trim());
                }
                if (StringUtils.hasText(updates.getOffice())) {
                    staff.setOffice(updates.getOffice().trim());
                }
                if (updates.getDepartmentId() != null && departmentRepository != null) {
                    departmentRepository.findById(updates.getDepartmentId()).ifPresent(staff::setDepartment);
                }
                staffRepository.save(staff);
            }
        }

        return getProfile(saved);
    }
}
