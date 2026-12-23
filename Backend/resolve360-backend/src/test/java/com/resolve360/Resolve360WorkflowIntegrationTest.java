package com.resolve360;

import com.resolve360.dto.AuthResponseDTO;
import com.resolve360.dto.UserResponseDTO;
import com.resolve360.model.Profile;
import com.resolve360.model.Student;
import com.resolve360.model.User;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.repository.StudentRepository;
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
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class Resolve360WorkflowIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProfileRepository profileRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private SupabaseProfileSyncService profileSyncService;

    @Value("${app.security.supabase.jwt-secret}")
    private String testJwtSecret;

    @MockitoBean
    private AIService aiService;

    @MockitoBean
    private SupabaseAuthClient supabaseAuthClient;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        when(supabaseAuthClient.signUpPublicStudent(anyString(), anyString(), anyString(), any()))
                .thenAnswer(invocation -> {
                    String name = invocation.getArgument(0);
                    String email = invocation.getArgument(1);
                    String phone = invocation.getArgument(3);
                    UUID authId = UUID.randomUUID();
                    User user = profileSyncService.upsertProfileAndUser(authId, name, email, phone, User.Role.STUDENT);
                    Student student = studentRepository.findByUserId(user.getId()).orElseGet(() -> {
                        Student s = new Student();
                        s.setUser(user);
                        s.setStudentId("STU-" + String.format("%04d", user.getId()));
                        return studentRepository.save(s);
                    });
                    String token = SupabaseTestJwtHelper.mintToken(user, testJwtSecret);
                    return new AuthResponseDTO(
                            "Registration successful",
                            UserResponseDTO.from(user, student, null),
                            token,
                            "Bearer",
                            null,
                            3600L
                    );
                });

        when(supabaseAuthClient.createAdminProvisionedUser(anyString(), anyString(), any(), any(), any()))
                .thenAnswer(invocation -> {
                    String name = invocation.getArgument(0);
                    String email = invocation.getArgument(1);
                    String phone = invocation.getArgument(3);
                    User.Role role = invocation.getArgument(4);
                    return profileSyncService.upsertProfileAndUser(
                            UUID.randomUUID(),
                            name,
                            email,
                            phone,
                            role != null ? role : User.Role.STUDENT
                    );
                });
    }

    @Test
    void fullEndToEndStudentRoutingStaffResolutionWorkflow() throws Exception {
        when(aiService.analyzeRequest(anyString(), any(), any())).thenReturn(Map.of(
                "category", "EXAMINATION",
                "priority", "HIGH",
                "urgency", "HIGH",
                "summary", "Student cannot download examination hall ticket.",
                "suggested_department", "Examination & Records",
                "reason", "Exam access issue.",
                "risk_level", "HIGH",
                "escalation_required", true
        ));

        // 1. Seed an Admin linked to Supabase Profile and obtain JWT
        UUID adminAuthId = UUID.randomUUID();
        User admin = profileSyncService.upsertProfileAndUser(
                adminAuthId,
                "Victoria Sterling",
                "admin@northbridge.edu",
                "+1 555 100 0001",
                User.Role.ADMIN
        );
        String adminToken = SupabaseTestJwtHelper.mintToken(admin, testJwtSecret);

        // 2. Admin creates Department
        MvcResult deptRes = mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "EXAM-CELL",
                                  "name": "Examination & Records",
                                  "description": "Hall tickets and transcripts",
                                  "email": "exams@northbridge.edu",
                                  "location": "Admin Hall 104",
                                  "slaHours": 24,
                                  "active": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Examination & Records"))
                .andExpect(jsonPath("$.code").value("EXAM-CELL"))
                .andReturn();
        long deptId = objectMapper.readTree(deptRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Admin creates Staff user linked to Department via Supabase Auth provisioning
        MvcResult staffRes = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Dr. Marcus Vance",
                                  "email": "marcus@northbridge.edu",
                                  "password": "MarcusStaff@2026!",
                                  "role": "STAFF",
                                  "departmentId": %d,
                                  "staffId": "STF-EX-101",
                                  "jobTitle": "Senior Exam Officer",
                                  "phone": "+1 555 200 1000"
                                }
                                """.formatted(deptId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.departmentId").value(deptId))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();
        long staffUserId = objectMapper.readTree(staffRes.getResponse().getContentAsString()).get("id").asLong();

        User staffUser = userRepository.findById(staffUserId).orElseThrow();
        String staffToken = SupabaseTestJwtHelper.mintToken(staffUser, testJwtSecret);

        // 4. Admin updates System Settings
        mockMvc.perform(put("/api/settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "universityName": "Northbridge University",
                                  "supportEmail": "help@northbridge.edu",
                                  "defaultSlaHours": 18,
                                  "maintenanceBannerEnabled": true,
                                  "maintenanceBannerText": "Planned sync tonight."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultSlaHours").value(18))
                .andExpect(jsonPath("$.maintenanceBannerEnabled").value(true));

        // 5. Student registers via Supabase Auth and receives JWT + Student profile
        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Aarav Sharma",
                                  "email": "aarav@northbridge.edu",
                                  "password": "StudentPass@123",
                                  "phone": "+1 555 111 2222"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andReturn();
        JsonNode regJson = objectMapper.readTree(regRes.getResponse().getContentAsString());
        String studentToken = regJson.get("accessToken").asString();
        long studentUserId = regJson.get("user").get("id").asLong();
        assertTrue(studentRepository.findByUserId(studentUserId).isPresent());

        // 6. Student updates profile via /api/auth/me
        mockMvc.perform(put("/api/auth/me")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Aarav Sharma",
                                  "phone": "+1 555 999 0000",
                                  "location": "Oakridge Hall 412"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location").value("Oakridge Hall 412"));

        // 7. Student can read departments
        mockMvc.perform(get("/api/departments")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Examination & Records"));

        // 8. Student submits a request (AI enriches summary & risk)
        MvcResult reqRes = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Unable to download hall ticket",
                                  "description": "Exam portal returns 502 when downloading hall ticket.",
                                  "category": "Examination & Transcripts",
                                  "priority": "CRITICAL"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.departmentId").value(deptId))
                .andExpect(jsonPath("$.departmentName").value("Examination & Records"))
                .andExpect(jsonPath("$.assignedStaffId").value(staffUserId))
                .andExpect(jsonPath("$.aiSummary").value("Student cannot download examination hall ticket."))
                .andExpect(jsonPath("$.riskLevel").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.escalationRequired").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.aiReason").value(org.hamcrest.Matchers.nullValue()))
                .andReturn();
        long requestId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/requests/{id}", requestId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escalationRequired").value(true));

        // 9. Attachment upload & download
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "error_screenshot.png",
                MediaType.IMAGE_PNG_VALUE,
                "fake-png-content".getBytes()
        );
        MvcResult attRes = mockMvc.perform(multipart("/api/requests/{id}/attachments", requestId)
                        .file(file)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("error_screenshot.png"))
                .andReturn();
        long attachmentId = objectMapper.readTree(attRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/requests/{id}/attachments/{attId}", requestId, attachmentId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        // 10. Another student cannot read Student A's request
        MvcResult otherReg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Maya Lin",
                                  "email": "maya@northbridge.edu",
                                  "password": "StudentPass@123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String otherStudentToken = objectMapper.readTree(otherReg.getResponse().getContentAsString())
                .get("accessToken").asString();

        mockMvc.perform(get("/api/requests/{id}", requestId)
                        .header("Authorization", "Bearer " + otherStudentToken))
                .andExpect(status().isForbidden());

        // 11. Admin routes request to department + staff using Staff's User ID
        mockMvc.perform(put("/api/routing/requests/{id}/assign", requestId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "departmentId": %d,
                                  "staffId": %d
                                }
                                """.formatted(deptId, staffUserId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departmentId").value(deptId))
                .andExpect(jsonPath("$.assignedStaffId").value(staffUserId))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // 12. Staff adds internal note + public reply; Student only sees public reply
        mockMvc.perform(post("/api/requests/{id}/comments", requestId)
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "text": "Internal registrar batch check", "isInternal": true }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/requests/{id}/comments", requestId)
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "text": "We have regenerated your hall ticket.", "isInternal": false }
                                """))
                .andExpect(status().isCreated());

        MvcResult studentView = mockMvc.perform(get("/api/requests/{id}", requestId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode commentsNode = objectMapper.readTree(studentView.getResponse().getContentAsString()).get("comments");
        assertEquals(1, commentsNode.size());
        assertEquals("We have regenerated your hall ticket.", commentsNode.get(0).get("text").asString());

        // 13. Staff resolves request with remarks; resolutionNote is persisted
        mockMvc.perform(post("/api/resolutions/requests/{id}/resolve", requestId)
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "remarks": "Cleared PDF queue lock and emailed copy." }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolutionNote").value("Cleared PDF queue lock and emailed copy."));

        // 14. Student notifications and history timeline
        MvcResult notifRes = mockMvc.perform(get("/api/notifications/my")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode notifs = objectMapper.readTree(notifRes.getResponse().getContentAsString());
        assertTrue(notifs.size() >= 2);
        long firstNotifId = notifs.get(0).get("id").asLong();

        mockMvc.perform(patch("/api/notifications/{id}/read", firstNotifId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(patch("/api/notifications/read-all")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/requests/{id}/history", requestId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Request Submitted"));
    }

    @Test
    void requestCreationSucceedsGracefullyWhenAiServiceFails() throws Exception {
        when(aiService.analyzeRequest(anyString(), any(), any()))
                .thenThrow(new RuntimeException("AI service unavailable"));

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Fallback Student",
                                  "email": "fallback@northbridge.edu",
                                  "password": "Password@123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String token = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .get("accessToken").asString();

        mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Campus Wi-Fi connection drops",
                                  "description": "Wi-Fi disconnects every 5 minutes in Engineering Hall."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Campus Wi-Fi connection drops"))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }
}
