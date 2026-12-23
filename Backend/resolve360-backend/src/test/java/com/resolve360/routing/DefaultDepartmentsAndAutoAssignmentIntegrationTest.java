package com.resolve360.routing;

import com.resolve360.model.Department;
import com.resolve360.model.Notification;
import com.resolve360.model.Staff;
import com.resolve360.model.Student;
import com.resolve360.model.SupportRequest;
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
import com.resolve360.security.SupabaseProfileSyncService;
import com.resolve360.security.SupabaseTestJwtHelper;
import com.resolve360.service.AIService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:default_departments_auto_assign_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;NON_KEYWORDS=YEAR,USER,VALUE"
})
class DefaultDepartmentsAndAutoAssignmentIntegrationTest {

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
    private AIService aiService;

    private User adminUser;
    private User studentUser;
    private Student studentProfile;
    private String adminToken;
    private String studentToken;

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

        adminUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "System Admin", "admin@dept-test.edu", "9876543210", User.Role.ADMIN
        );
        studentUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Asha Student", "asha@dept-test.edu", "9876543211", User.Role.STUDENT
        );

        studentProfile = new Student();
        studentProfile.setUser(studentUser);
        studentProfile.setStudentId("STU-9001");
        studentProfile.setCourse("B.Tech CSE");
        studentProfile.setDepartment("Computer Science");
        studentProfile.setYear(2);
        studentProfile.setSection("A");
        studentProfile = studentRepository.save(studentProfile);

        adminToken = SupabaseTestJwtHelper.mintToken(adminUser, testJwtSecret);
        studentToken = SupabaseTestJwtHelper.mintToken(studentUser, testJwtSecret);
    }

    @Test
    void adminInitializesTenPredefinedDepartmentsIdempotentlyPreservingExistingRecords() throws Exception {
        // Unauthenticated and student access must be blocked
        mockMvc.perform(post("/api/departments/initialize-defaults"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/departments/initialize-defaults")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Pre-seed one existing department with custom contact details that must be preserved
        Department preExisting = new Department();
        preExisting.setCode("EXAM");
        preExisting.setDepartmentName("Examination Department");
        preExisting.setDescription("Existing custom description");
        preExisting.setContactEmail("custom-exam@university.edu");
        preExisting.setActive(true);
        departmentRepository.save(preExisting);

        // First initialization creates remaining 9 and preserves the 1 existing record
        mockMvc.perform(post("/api/departments/initialize-defaults")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(9))
                .andExpect(jsonPath("$.skippedCount").value(1))
                .andExpect(jsonPath("$.totalDefaultCount").value(10));

        List<Department> all = departmentRepository.findAll();
        assertEquals(10, all.size());
        Set<String> codes = all.stream().map(Department::getCode).collect(Collectors.toSet());
        assertEquals(Set.of("EXAM", "ACAD", "FIN", "IT", "SW", "ADMIN", "LIB", "HOSTEL", "PLAC", "TRANS"), codes);

        Department preservedExam = departmentRepository.findByCodeIgnoreCase("EXAM").orElseThrow();
        assertEquals("Existing custom description", preservedExam.getDescription());
        assertEquals("custom-exam@university.edu", preservedExam.getContactEmail());

        // Second initialization creates 0 and skips all 10
        mockMvc.perform(post("/api/departments/initialize-defaults")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(0))
                .andExpect(jsonPath("$.skippedCount").value(10));

        assertEquals(10, departmentRepository.count());
    }

    @Test
    void aiRecommendationAssignsDepartmentAndLeastLoadedEligibleStaffWithNotifications() throws Exception {
        mockMvc.perform(post("/api/departments/initialize-defaults")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        Department examDept = departmentRepository.findByCodeIgnoreCase("EXAM").orElseThrow();
        Department itDept = departmentRepository.findByCodeIgnoreCase("IT").orElseThrow();

        User busyExamUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Exam Staff Busy", "busy.exam@dept-test.edu", "9111111111", User.Role.STAFF
        );
        Staff busyExamStaff = createStaff(busyExamUser, examDept, "STF-EXAM-1", true);

        User idleExamUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Exam Staff LeastLoaded", "idle.exam@dept-test.edu", "9222222222", User.Role.STAFF
        );
        Staff idleExamStaff = createStaff(idleExamUser, examDept, "STF-EXAM-2", true);

        User unavailableExamUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Exam Staff Unavailable", "off.exam@dept-test.edu", "9333333333", User.Role.STAFF
        );
        createStaff(unavailableExamUser, examDept, "STF-EXAM-3", false);

        User itStaffUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "IT Staff", "it@dept-test.edu", "9444444444", User.Role.STAFF
        );
        createStaff(itStaffUser, itDept, "STF-IT-1", true);

        // Give busyExamStaff 1 existing IN_PROGRESS request so idleExamStaff (0 active) must be picked first
        SupportRequest existingWork = new SupportRequest();
        existingWork.setTicketCode("REQ-2026-0999");
        existingWork.setStudent(studentProfile);
        existingWork.setTitle("Existing Exam Ticket");
        existingWork.setDescription("Existing workload");
        existingWork.setDepartment(examDept);
        existingWork.setStaff(busyExamStaff);
        existingWork.setStatus(SupportRequest.Status.IN_PROGRESS);
        supportRequestRepository.save(existingWork);

        when(aiService.analyzeRequest(anyString(), any(), any())).thenReturn(Map.of(
                "category", "EXAMINATION",
                "priority", "HIGH",
                "urgency", "HIGH",
                "summary", "Student cannot download examination hall ticket.",
                "suggested_department", "Examination Department",
                "reason", "Hall ticket download issue belongs to Examination Department.",
                "risk_level", "HIGH",
                "escalation_required", true
        ));

        mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Hall ticket not visible",
                                  "description": "I cannot access my semester examination hall ticket on the portal."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentId").value(examDept.getId()))
                .andExpect(jsonPath("$.departmentName").value("Examination Department"))
                .andExpect(jsonPath("$.aiSuggestedDepartment").value("Examination Department"))
                .andExpect(jsonPath("$.staffId").value(idleExamStaff.getId()))
                .andExpect(jsonPath("$.assignedStaffName").value("Exam Staff LeastLoaded"))
                .andExpect(jsonPath("$.backendStatus").value("IN_PROGRESS"));

        List<Notification> staffNotifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(idleExamUser.getId());
        assertTrue(staffNotifications.stream().anyMatch(n -> n.getType() == Notification.NotificationType.REQUEST_ASSIGNED));

        List<Notification> studentNotifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(studentUser.getId());
        assertTrue(studentNotifications.stream().anyMatch(n -> n.getType() == Notification.NotificationType.REQUEST_ASSIGNED));

        // Staff directory reports updated workload (1 for both exam staff now)
        mockMvc.perform(get("/api/staff/directory")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.employeeId=='STF-EXAM-2')].assignedWorkload").value(1));
    }

    @Test
    void awaitingRequestAutoAssignsWhenDepartmentStaffBecomesAvailableAndHandlesInvalidOrDownAi() throws Exception {
        mockMvc.perform(post("/api/departments/initialize-defaults")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        Department libDept = departmentRepository.findByCodeIgnoreCase("LIB").orElseThrow();

        User libStaffUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Library Staff", "lib@dept-test.edu", "9555555555", User.Role.STAFF
        );
        Staff libStaff = createStaff(libStaffUser, libDept, "STF-LIB-1", false);

        // 1) Valid department but no available staff -> department saved, staffId null, status ASSIGNED
        when(aiService.analyzeRequest(anyString(), any(), any())).thenReturn(Map.of(
                "category", "OTHER",
                "priority", "MEDIUM",
                "urgency", "MEDIUM",
                "summary", "Library book fine dispute.",
                "suggested_department", "LIB",
                "reason", "Matched by LIB short code.",
                "risk_level", "LOW",
                "escalation_required", false
        ));

        String responseBody = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Library fine issue",
                                  "description": "Book return was marked late wrongly."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentId").value(libDept.getId()))
                .andExpect(jsonPath("$.staffId").doesNotExist())
                .andExpect(jsonPath("$.backendStatus").value("ASSIGNED"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertNotNull(responseBody);

        // When Library staff becomes available, awaiting request is automatically assigned
        mockMvc.perform(put("/api/staff/" + libStaff.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeId": "STF-LIB-1",
                                  "designation": "Librarian",
                                  "available": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        List<SupportRequest> libRequests = supportRequestRepository.findByDepartmentId(libDept.getId());
        assertEquals(1, libRequests.size());
        assertEquals(libStaff.getId(), libRequests.get(0).getStaff().getId());
        assertEquals(SupportRequest.Status.IN_PROGRESS, libRequests.get(0).getStatus());

        // 2) Non-existent recommended department -> kept unassigned with explanation
        when(aiService.analyzeRequest(anyString(), any(), any())).thenReturn(Map.of(
                "category", "OTHER",
                "priority", "LOW",
                "urgency", "LOW",
                "summary", "Unknown query.",
                "suggested_department", "Nonexistent Space Division",
                "reason", "Outside catalog.",
                "risk_level", "LOW",
                "escalation_required", false
        ));

        mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Unmatched dept test",
                                  "description": "This does not match any active department."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentId").doesNotExist())
                .andExpect(jsonPath("$.staffId").doesNotExist())
                .andExpect(jsonPath("$.backendStatus").value("SUBMITTED"));

        // 3) AI service unavailable -> request still saves cleanly awaiting assignment
        when(aiService.analyzeRequest(anyString(), any(), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "AI offline"));

        mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Request when AI offline",
                                  "description": "Should still submit safely even if Python AI service is down."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentId").doesNotExist())
                .andExpect(jsonPath("$.staffId").doesNotExist())
                .andExpect(jsonPath("$.backendStatus").value("SUBMITTED"));
    }

    private Staff createStaff(User user, Department department, String employeeId, boolean available) {
        Staff staff = new Staff();
        staff.setUser(user);
        staff.setDepartment(department);
        staff.setEmployeeId(employeeId);
        staff.setDesignation("Support Officer");
        staff.setAvailable(available);
        return staffRepository.save(staff);
    }
}
