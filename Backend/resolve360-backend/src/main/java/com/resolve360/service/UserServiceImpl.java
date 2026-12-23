package com.resolve360.service;

import com.resolve360.dto.UserRequestDTO;
import com.resolve360.dto.UserResponseDTO;
import com.resolve360.model.Department;
import com.resolve360.model.Staff;
import com.resolve360.model.Student;
import com.resolve360.model.User;
import com.resolve360.repository.DepartmentRepository;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.repository.StaffRepository;
import com.resolve360.repository.StudentRepository;
import com.resolve360.repository.UserRepository;
import com.resolve360.security.ActiveUserStatusCache;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;

    @Autowired(required = false)
    private StudentRepository studentRepository;

    @Autowired(required = false)
    private StaffRepository staffRepository;

    @Autowired(required = false)
    private DepartmentRepository departmentRepository;

    @Autowired(required = false)
    private ActiveUserStatusCache activeUserStatusCache;

    @Autowired(required = false)
    private RoutingService routingService;

    public UserServiceImpl(UserRepository userRepository, ProfileRepository profileRepository) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
    }

    @Override
    public void validateBeforeProvisioning(UserRequestDTO request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User payload is required");
        }
        if (!StringUtils.hasText(request.getEmail())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }
        if (StringUtils.hasText(request.getStaffId()) && staffRepository != null
                && staffRepository.findByEmployeeId(request.getStaffId().trim()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee ID already exists");
        }
        if (request.getDepartmentId() != null && departmentRepository != null
                && departmentRepository.findById(request.getDepartmentId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found");
        }
    }

    @Override
    @Transactional
    public User createUser(User user) {
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }
        user.setPassword(null);
        if (user.getActive() == null) {
            user.setActive(true);
        }
        user.setUpdatedAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    @Override
    @Transactional
    public UserResponseDTO createUserProfile(UserRequestDTO request) {
        User user = request.toEntity();
        if (user.getRole() == null) {
            user.setRole(User.Role.STUDENT);
        }
        String normalizedEmail = user.getEmail() != null ? user.getEmail().trim().toLowerCase() : "";
        if (!StringUtils.hasText(normalizedEmail)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        user.setEmail(normalizedEmail);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }
        user.setPassword(null);
        if (user.getActive() == null) {
            user.setActive(true);
        }
        user.setUpdatedAt(LocalDateTime.now());
        User saved = userRepository.save(user);
        syncRoleProfile(saved, request);
        return buildProfile(saved);
    }

    @Override
    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    @Override
    public UserResponseDTO getUserProfileById(Long id) {
        return buildProfile(getUserById(id));
    }

    @Override
    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    @Override
    public UserResponseDTO getUserProfileByEmail(String email) {
        return buildProfile(getUserByEmail(email));
    }

    @Override
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Override
    public List<UserResponseDTO> getAllUserProfiles() {
        return userRepository.findAll().stream()
                .map(this::buildProfile)
                .toList();
    }

    @Override
    @Transactional
    public User updateUser(Long id, User user) {
        User existingUser = getUserById(id);

        if (StringUtils.hasText(user.getName())) {
            existingUser.setName(user.getName().trim());
        }
        if (StringUtils.hasText(user.getEmail())) {
            existingUser.setEmail(user.getEmail().trim().toLowerCase());
        }
        if (user.getPhone() != null) {
            existingUser.setPhone(user.getPhone());
        }
        if (user.getRole() != null) {
            existingUser.setRole(user.getRole());
        }
        if (user.getActive() != null) {
            existingUser.setActive(user.getActive());
        }
        existingUser.setUpdatedAt(LocalDateTime.now());

        User saved = userRepository.save(existingUser);
        syncSupabaseProfile(saved);
        if (activeUserStatusCache != null) {
            activeUserStatusCache.evict(saved.getId());
        }
        return saved;
    }

    @Override
    @Transactional
    public UserResponseDTO updateUserProfile(Long id, UserRequestDTO request) {
        User existingUser = getUserById(id);
        if (StringUtils.hasText(request.getName())) {
            existingUser.setName(request.getName().trim());
        }
        if (StringUtils.hasText(request.getEmail())) {
            String normalizedEmail = request.getEmail().trim().toLowerCase();
            if (!normalizedEmail.equalsIgnoreCase(existingUser.getEmail())
                    && userRepository.existsByEmail(normalizedEmail)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
            }
            existingUser.setEmail(normalizedEmail);
        }
        if (request.getPhone() != null) {
            existingUser.setPhone(request.getPhone().trim());
        }
        if (request.getRole() != null) {
            existingUser.setRole(request.getRole());
        }
        if (request.getActive() != null) {
            existingUser.setActive(request.getActive());
        }
        existingUser.setUpdatedAt(LocalDateTime.now());

        User saved = userRepository.save(existingUser);
        syncSupabaseProfile(saved);
        if (activeUserStatusCache != null) {
            activeUserStatusCache.evict(saved.getId());
        }
        syncRoleProfile(saved, request);
        return buildProfile(saved);
    }

    @Override
    @Transactional
    public UserResponseDTO updateUserStatus(Long id, boolean active) {
        User existingUser = getUserById(id);
        existingUser.setActive(active);
        existingUser.setUpdatedAt(LocalDateTime.now());
        User saved = userRepository.save(existingUser);
        if (activeUserStatusCache != null) {
            activeUserStatusCache.evict(saved.getId());
        }
        if (active && routingService != null && staffRepository != null) {
            staffRepository.findByUserId(saved.getId()).ifPresent(staff -> {
                if (staff.getDepartment() != null && Boolean.TRUE.equals(staff.getAvailable())) {
                    routingService.assignUnassignedRequestsForDepartment(staff.getDepartment().getId());
                }
            });
        }
        return buildProfile(saved);
    }

    @Override
    public UserResponseDTO resendStaffActivation(Long id) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Staff accounts are provisioned directly via Supabase Auth"
        );
    }

    @Override
    @Transactional
    public void deleteUser(Long id) {
        User user = getUserById(id);
        if (user.getAuthUserId() != null) {
            profileRepository.findById(user.getAuthUserId()).ifPresent(profileRepository::delete);
        }
        userRepository.delete(user);
        if (activeUserStatusCache != null) {
            activeUserStatusCache.evict(id);
        }
    }

    private void syncSupabaseProfile(User saved) {
        if (saved.getAuthUserId() == null) {
            return;
        }
        profileRepository.findById(saved.getAuthUserId()).ifPresent(profile -> {
            profile.setName(saved.getName());
            profile.setEmail(saved.getEmail());
            profile.setPhone(saved.getPhone());
            if (saved.getRole() != null) {
                profile.setRole(saved.getRole());
            }
            profile.setUpdatedAt(LocalDateTime.now());
            profileRepository.save(profile);
        });
    }

    private UserResponseDTO buildProfile(User user) {
        if (user.getId() == null || !userRepository.existsById(user.getId())) {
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

    private void syncRoleProfile(User saved, UserRequestDTO request) {
        if (saved.getId() == null || !userRepository.existsById(saved.getId())) {
            return;
        }
        if (saved.getRole() == User.Role.STUDENT && studentRepository != null) {
            Student student = studentRepository.findByUserId(saved.getId()).orElseGet(() -> {
                Student s = new Student();
                s.setUser(saved);
                return s;
            });
            if (StringUtils.hasText(request.getStudentId())) {
                student.setStudentId(request.getStudentId().trim());
            } else if (!StringUtils.hasText(student.getStudentId())) {
                student.setStudentId("STU-" + String.format("%04d", saved.getId()));
            }
            if (StringUtils.hasText(request.getDepartmentName())) {
                student.setDepartment(request.getDepartmentName().trim());
            }
            if (StringUtils.hasText(request.getProgram())) {
                student.setCourse(request.getProgram().trim());
            }
            if (StringUtils.hasText(request.getYearOfStudy())) {
                student.setYearOfStudy(request.getYearOfStudy().trim());
            }
            if (StringUtils.hasText(request.getLocation())) {
                student.setLocation(request.getLocation().trim());
            }
            studentRepository.save(student);
        } else if ((saved.getRole() == User.Role.STAFF || saved.getRole() == User.Role.ADMIN)
                && staffRepository != null) {
            Staff staff = staffRepository.findByUserId(saved.getId()).orElseGet(() -> {
                Staff st = new Staff();
                st.setUser(saved);
                st.setAvailable(true);
                return st;
            });
            if (StringUtils.hasText(request.getStaffId())) {
                String normalizedStaffId = request.getStaffId().trim();
                staffRepository.findByEmployeeId(normalizedStaffId)
                        .filter(existing -> !existing.getId().equals(staff.getId()))
                        .ifPresent(existing -> {
                            throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee ID already exists");
                        });
                staff.setEmployeeId(normalizedStaffId);
            } else if (!StringUtils.hasText(staff.getEmployeeId())) {
                staff.setEmployeeId("STF-" + String.format("%04d", saved.getId()));
            }
            if (StringUtils.hasText(request.getJobTitle())) {
                staff.setDesignation(request.getJobTitle().trim());
            }
            if (StringUtils.hasText(request.getOffice())) {
                staff.setOffice(request.getOffice().trim());
            }
            if (request.getAvailable() != null) {
                staff.setAvailable(request.getAvailable());
            }
            if (request.getDepartmentId() != null && departmentRepository != null) {
                Department dept = departmentRepository.findById(request.getDepartmentId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
                staff.setDepartment(dept);
            }
            Staff savedStaff = staffRepository.saveAndFlush(staff);
            if (routingService != null
                    && savedStaff.getDepartment() != null
                    && Boolean.TRUE.equals(savedStaff.getAvailable())
                    && !Boolean.FALSE.equals(saved.getActive())) {
                routingService.assignUnassignedRequestsForDepartment(savedStaff.getDepartment().getId());
            }
        }
    }
}
