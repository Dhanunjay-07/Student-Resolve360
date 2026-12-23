package com.resolve360.staff;

import com.resolve360.model.Department;
import com.resolve360.model.Staff;
import com.resolve360.model.User;
import com.resolve360.repository.DepartmentRepository;
import com.resolve360.repository.NotificationRepository;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.repository.RequestAttachmentRepository;
import com.resolve360.repository.RequestCommentRepository;
import com.resolve360.repository.RequestHistoryRepository;
import com.resolve360.repository.RequestLifecycleEventRepository;
import com.resolve360.repository.StaffRepository;
import com.resolve360.repository.StudentRepository;
import com.resolve360.repository.SupportRequestRepository;
import com.resolve360.repository.TaskRepository;
import com.resolve360.repository.UserRepository;
import com.resolve360.security.SupabaseAuthClient;
import com.resolve360.security.SupabaseProfileSyncService;
import com.resolve360.security.SupabaseTestJwtHelper;
import com.resolve360.service.AIService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:staff_management_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;NON_KEYWORDS=YEAR,USER,VALUE"
})
class StaffManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private StaffRepository staffRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProfileRepository profileRepository;

    @Autowired
    private SupportRequestRepository supportRequestRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private RequestHistoryRepository requestHistoryRepository;

    @Autowired
    private RequestCommentRepository requestCommentRepository;

    @Autowired
    private RequestAttachmentRepository requestAttachmentRepository;

    @Autowired
    private RequestLifecycleEventRepository lifecycleEventRepository;

    @Autowired
    private SupabaseProfileSyncService profileSyncService;

    @Value("${app.security.supabase.jwt-secret}")
    private String testJwtSecret;

    @MockitoBean
    private SupabaseAuthClient supabaseAuthClient;

    @MockitoBean
    private AIService aiService;

    private User adminUser;
    private User studentUser;
    private User existingStaffUser;
    private Staff existingStaff;
    private Department examCell;
    private Department itSupport;
    private String adminToken;
    private String studentToken;
    private String staffToken;

    @BeforeEach
    void setUp() throws Exception {
        lifecycleEventRepository.deleteAll();
        notificationRepository.deleteAll();
        requestHistoryRepository.deleteAll();
        requestCommentRepository.deleteAll();
        requestAttachmentRepository.deleteAll();
        taskRepository.deleteAll();
        supportRequestRepository.deleteAll();
        staffRepository.deleteAll();
        studentRepository.deleteAll();
        departmentRepository.deleteAll();
        userRepository.deleteAll();
        profileRepository.deleteAll();

        examCell = new Department();
        examCell.setDepartmentName("Examination Cell");
        examCell.setActive(true);
        examCell = departmentRepository.save(examCell);

        itSupport = new Department();
        itSupport.setDepartmentName("IT Support");
        itSupport.setActive(true);
        itSupport = departmentRepository.save(itSupport);

        adminUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "System Admin", "admin@test.edu", "9876543210", User.Role.ADMIN
        );
        studentUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Student One", "student@test.edu", "9876543211", User.Role.STUDENT
        );
        existingStaffUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Existing Staff", "existing.staff@test.edu", "9876543212", User.Role.STAFF
        );

        existingStaff = new Staff();
        existingStaff.setUser(existingStaffUser);
        existingStaff.setDepartment(itSupport);
        existingStaff.setEmployeeId("STF-1001");
        existingStaff.setDesignation("IT Analyst");
        existingStaff.setAvailable(true);
        existingStaff = staffRepository.save(existingStaff);

        adminToken = SupabaseTestJwtHelper.mintToken(adminUser, testJwtSecret);
        studentToken = SupabaseTestJwtHelper.mintToken(studentUser, testJwtSecret);
        staffToken = SupabaseTestJwtHelper.mintToken(existingStaffUser, testJwtSecret);

        when(supabaseAuthClient.createAdminProvisionedUser(
                anyString(), anyString(), anyString(), nullable(String.class), any(User.Role.class)))
                .thenAnswer(inv -> {
                    String name = inv.getArgument(0);
                    String email = inv.getArgument(1);
                    String phone = inv.getArgument(3);
                    User.Role role = inv.getArgument(4);
                    return profileSyncService.upsertProfileAndUser(
                            UUID.randomUUID(), name, email, phone, role
                    );
                });
    }

    @Test
    void adminCanCreateViewEditActivateAndDeactivateStaffEndToEnd() throws Exception {
        // Admin creates staff account + linked Staff profile via /api/users
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Priya Nair",
                                  "email": "priya.nair@test.edu",
                                  "password": "StaffPass@123",
                                  "phone": "9988776655",
                                  "role": "STAFF",
                                  "departmentId": %d,
                                  "staffId": "STF-2001",
                                  "jobTitle": "Examination Officer",
                                  "available": true,
                                  "active": true
                                }
                                """.formatted(examCell.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("priya.nair@test.edu"))
                .andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.staffId").value("STF-2001"))
                .andExpect(jsonPath("$.departmentId").value(examCell.getId()))
                .andExpect(jsonPath("$.departmentName").value("Examination Cell"))
                .andExpect(jsonPath("$.jobTitle").value("Examination Officer"))
                .andExpect(jsonPath("$.available").value(true));

        verify(supabaseAuthClient, times(1)).createAdminProvisionedUser(
                "Priya Nair", "priya.nair@test.edu", "StaffPass@123", "9988776655", User.Role.STAFF);

        User createdUser = userRepository.findByEmail("priya.nair@test.edu").orElseThrow();
        Staff createdStaff = staffRepository.findByEmployeeId("STF-2001").orElseThrow();
        assertEquals(createdUser.getId(), createdStaff.getUser().getId());
        assertEquals(examCell.getId(), createdStaff.getDepartment().getId());
        assertTrue(profileRepository.findById(createdUser.getAuthUserId()).isPresent());

        // Directory endpoint returns merged user + staff + department + active status
        mockMvc.perform(get("/api/staff/directory")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.employeeId=='STF-2001')].name").value("Priya Nair"))
                .andExpect(jsonPath("$[?(@.employeeId=='STF-2001')].departmentName").value("Examination Cell"))
                .andExpect(jsonPath("$[?(@.employeeId=='STF-2001')].active").value(true));

        // Edit staff details & reassign department + availability
        mockMvc.perform(put("/api/users/" + createdUser.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Priya Nair Updated",
                                  "email": "priya.nair@test.edu",
                                  "phone": "9988770000",
                                  "role": "STAFF",
                                  "departmentId": %d,
                                  "staffId": "STF-2001",
                                  "jobTitle": "Senior Exam Coordinator",
                                  "available": false
                                }
                                """.formatted(itSupport.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Priya Nair Updated"))
                .andExpect(jsonPath("$.departmentId").value(itSupport.getId()))
                .andExpect(jsonPath("$.jobTitle").value("Senior Exam Coordinator"))
                .andExpect(jsonPath("$.available").value(false));

        // Deactivate newly created staff user and verify their JWT is blocked
        String createdStaffToken = SupabaseTestJwtHelper.mintToken(createdUser, testJwtSecret);
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + createdStaffToken))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/users/" + createdUser.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "active": false }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        assertFalse(userRepository.findById(createdUser.getId()).orElseThrow().getActive());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + createdStaffToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("User account is inactive"));

        // Re-activate staff account
        mockMvc.perform(patch("/api/users/" + createdUser.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "active": true }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + createdStaffToken))
                .andExpect(status().isOk());
    }

    @Test
    void duplicateEmailAndEmployeeIdAreRejectedBeforeProvisioning() throws Exception {
        // Duplicate email must fail with 409 before Supabase Auth call
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Duplicate Email",
                                  "email": "existing.staff@test.edu",
                                  "password": "Password@123",
                                  "role": "STAFF",
                                  "departmentId": %d,
                                  "staffId": "STF-9999",
                                  "jobTitle": "Support Lead"
                                }
                                """.formatted(examCell.getId())))
                .andExpect(status().isConflict());

        // Duplicate employeeId must fail with 409 before Supabase Auth call
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Duplicate Employee Id",
                                  "email": "new.staff@test.edu",
                                  "password": "Password@123",
                                  "role": "STAFF",
                                  "departmentId": %d,
                                  "staffId": "STF-1001",
                                  "jobTitle": "Support Lead"
                                }
                                """.formatted(examCell.getId())))
                .andExpect(status().isConflict());

        verify(supabaseAuthClient, never()).createAdminProvisionedUser(
                anyString(), anyString(), anyString(), nullable(String.class), any(User.Role.class));

        // Direct POST /api/staff with duplicate employeeId fails with 409
        User unlinkedStaffUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Another Staff", "another@test.edu", "9111111111", User.Role.STAFF
        );
        mockMvc.perform(post("/api/staff")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user": { "id": %d },
                                  "department": { "id": %d },
                                  "employeeId": "STF-1001",
                                  "designation": "Officer",
                                  "available": true
                                }
                                """.formatted(unlinkedStaffUser.getId(), examCell.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void onlyAdminCanManageStaffAccountsAndProfiles() throws Exception {
        // Missing token -> 401
        mockMvc.perform(get("/api/staff/directory"))
                .andExpect(status().isUnauthorized());

        // Student cannot access directory or mutate staff/users -> 403
        mockMvc.perform(get("/api/staff/directory")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Blocked Staff",
                                  "email": "blocked@test.edu",
                                  "password": "Password@123",
                                  "role": "STAFF"
                                }
                                """))
                .andExpect(status().isForbidden());

        // Staff can view directory (200) but cannot create/update/deactivate/delete staff (403)
        mockMvc.perform(get("/api/staff/directory")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/staff")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user": { "id": %d },
                                  "department": { "id": %d },
                                  "employeeId": "STF-3333"
                                }
                                """.formatted(studentUser.getId(), examCell.getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/staff/" + existingStaff.getId())
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeId": "STF-1001",
                                  "designation": "Self Edit",
                                  "available": false
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/users/" + existingStaffUser.getId() + "/status")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "active": false }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/staff/" + existingStaff.getId())
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());
    }
}
