package com.resolve360.student;

import com.resolve360.model.Student;
import com.resolve360.model.User;
import com.resolve360.repository.NotificationRepository;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.repository.RequestAttachmentRepository;
import com.resolve360.repository.RequestCommentRepository;
import com.resolve360.repository.RequestHistoryRepository;
import com.resolve360.repository.RequestLifecycleEventRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        "spring.datasource.url=jdbc:h2:mem:student_profile_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;NON_KEYWORDS=YEAR,USER,VALUE"
})
class StudentProfileIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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

    private User studentA;
    private User studentB;
    private User adminUser;
    private String studentAToken;
    private String studentBToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        lifecycleEventRepository.deleteAll();
        notificationRepository.deleteAll();
        requestHistoryRepository.deleteAll();
        requestCommentRepository.deleteAll();
        requestAttachmentRepository.deleteAll();
        taskRepository.deleteAll();
        supportRequestRepository.deleteAll();
        studentRepository.deleteAll();
        userRepository.deleteAll();
        profileRepository.deleteAll();

        studentA = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Student A", "studenta@test.edu", "9876543210", User.Role.STUDENT
        );
        studentB = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Student B", "studentb@test.edu", "9876543211", User.Role.STUDENT
        );
        adminUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Admin User", "admin@test.edu", "9876543212", User.Role.ADMIN
        );

        studentAToken = SupabaseTestJwtHelper.mintToken(studentA, testJwtSecret);
        studentBToken = SupabaseTestJwtHelper.mintToken(studentB, testJwtSecret);
        adminToken = SupabaseTestJwtHelper.mintToken(adminUser, testJwtSecret);
    }

    @Test
    void studentCanCreateRetrieveUpdateOwnProfileAndSubmitSupportRequestWithoutDuplicates() throws Exception {
        // Before creation, GET /api/students/me/profile returns 404
        mockMvc.perform(get("/api/students/me/profile")
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isNotFound());

        // Student creates own profile even if request payload tries passing another userId
        mockMvc.perform(post("/api/students/me/profile")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": %d,
                                  "studentId": "2400031518",
                                  "course": "B.Tech CSE",
                                  "department": "Computer Science",
                                  "year": 2,
                                  "section": "S12"
                                }
                                """.formatted(studentB.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(studentA.getId()))
                .andExpect(jsonPath("$.studentId").value("2400031518"))
                .andExpect(jsonPath("$.course").value("B.Tech CSE"))
                .andExpect(jsonPath("$.department").value("Computer Science"))
                .andExpect(jsonPath("$.year").value(2))
                .andExpect(jsonPath("$.section").value("S12"));

        assertEquals(1L, studentRepository.count());

        // Duplicate POST returns existing profile cleanly without creating a second row
        mockMvc.perform(post("/api/students/me/profile")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studentId": "OTHER-999",
                                  "course": "MBA",
                                  "department": "Management",
                                  "year": 1,
                                  "section": "A"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value("2400031518"))
                .andExpect(jsonPath("$.userId").value(studentA.getId()));

        assertEquals(1L, studentRepository.count());

        // Retrieve own profile & update permitted enrollment fields
        mockMvc.perform(get("/api/students/me/profile")
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value("2400031518"));

        mockMvc.perform(put("/api/students/me/profile")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studentId": "2400031518",
                                  "course": "B.Tech CSE (Honors)",
                                  "department": "CSE",
                                  "year": 3,
                                  "section": "S14"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.course").value("B.Tech CSE (Honors)"))
                .andExpect(jsonPath("$.year").value(3));

        // Support request creation succeeds for the completed student profile
        when(aiService.analyzeRequest(anyString(), any(), any())).thenReturn(Map.of(
                "category", "ACADEMIC",
                "priority", "MEDIUM",
                "urgency", "MEDIUM",
                "summary", "Timetable clash issue."
        ));

        mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Lab schedule overlap",
                                  "description": "Two core labs overlap on Tuesday afternoon.",
                                  "category": "ACADEMIC",
                                  "priority": "MEDIUM",
                                  "urgency": "MEDIUM"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value(studentA.getId()))
                .andExpect(jsonPath("$.studentNumber").value("2400031518"));
    }

    @Test
    void enforcesIsolationAdminProvisioningUnauthenticatedAndValidationRules() throws Exception {
        // Unauthenticated requests are rejected with 401
        mockMvc.perform(get("/api/students/me/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/students/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":\"S1\",\"course\":\"CS\"}"))
                .andExpect(status().isUnauthorized());

        // Student cannot directly call admin POST /api/students for another user
        mockMvc.perform(post("/api/students")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user": { "id": %d },
                                  "studentId": "HACK-001",
                                  "course": "CSE"
                                }
                                """.formatted(studentB.getId())))
                .andExpect(status().isForbidden());

        // Invalid enrollment payload is rejected with 400
        mockMvc.perform(post("/api/students/me/profile")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studentId": "",
                                  "course": "B.Tech CSE",
                                  "year": 2
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/students/me/profile")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studentId": "STU-A1",
                                  "course": "B.Tech CSE",
                                  "year": 10
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Admin creates profile for Student B
        mockMvc.perform(post("/api/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user": { "id": %d },
                                  "studentId": "ADM-STU-B",
                                  "course": "B.Sc Data Science",
                                  "department": "Mathematics",
                                  "year": 2,
                                  "section": "B1"
                                }
                                """.formatted(studentB.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(studentB.getId()))
                .andExpect(jsonPath("$.studentId").value("ADM-STU-B"));

        Student bRecord = studentRepository.findByUserId(studentB.getId()).orElseThrow();

        // Student A cannot retrieve Student B's profile by ID
        mockMvc.perform(get("/api/students/{id}", bRecord.getId())
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isForbidden());

        // Student A cannot claim Student B's studentId
        mockMvc.perform(post("/api/students/me/profile")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studentId": "ADM-STU-B",
                                  "course": "B.Tech CSE",
                                  "year": 1
                                }
                                """))
                .andExpect(status().isConflict());
    }
}
