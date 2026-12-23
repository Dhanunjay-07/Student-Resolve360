package com.resolve360.routing;

import com.resolve360.model.Department;
import com.resolve360.model.Staff;
import com.resolve360.model.Student;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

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
        "spring.datasource.url=jdbc:h2:mem:routing_assoc_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;NON_KEYWORDS=YEAR,USER,VALUE"
})
class RequestRoutingAndAssociationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProfileRepository profileRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private StaffRepository staffRepository;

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
    private User otherStudentUser;
    private Student studentRecord;
    private Department examCell;
    private Department itSupport;
    private Staff availableExamStaff;
    private Staff unavailableItStaff;
    private String studentToken;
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
        staffRepository.deleteAll();
        studentRepository.deleteAll();
        departmentRepository.deleteAll();
        userRepository.deleteAll();
        profileRepository.deleteAll();

        adminUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "System Admin", "admin@test.edu", "9999999990", User.Role.ADMIN
        );
        studentUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Dhanunjay", "dhanu@test.edu", "9999999991", User.Role.STUDENT
        );
        otherStudentUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Other Student", "other@test.edu", "9999999992", User.Role.STUDENT
        );
        User examStaffUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "Exam Officer", "examstaff@test.edu", "9999999993", User.Role.STAFF
        );
        User itStaffUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "IT Engineer", "itstaff@test.edu", "9999999994", User.Role.STAFF
        );

        studentRecord = new Student();
        studentRecord.setUser(studentUser);
        studentRecord.setStudentId("2400031518");
        studentRecord.setCourse("B.Tech CSE");
        studentRecord = studentRepository.save(studentRecord);

        Student otherStudentRecord = new Student();
        otherStudentRecord.setUser(otherStudentUser);
        otherStudentRecord.setStudentId("2400039999");
        otherStudentRecord.setCourse("B.Tech ECE");
        studentRepository.save(otherStudentRecord);

        examCell = new Department();
        examCell.setCode("EXAM");
        examCell.setDepartmentName("Examination Cell");
        examCell.setSlaHours(12);
        examCell.setActive(true);
        examCell = departmentRepository.save(examCell);

        itSupport = new Department();
        itSupport.setCode("IT");
        itSupport.setDepartmentName("IT Support");
        itSupport.setSlaHours(24);
        itSupport.setActive(true);
        itSupport = departmentRepository.save(itSupport);

        availableExamStaff = new Staff();
        availableExamStaff.setUser(examStaffUser);
        availableExamStaff.setDepartment(examCell);
        availableExamStaff.setEmployeeId("EMP-EX-1");
        availableExamStaff.setAvailable(true);
        availableExamStaff = staffRepository.save(availableExamStaff);

        unavailableItStaff = new Staff();
        unavailableItStaff.setUser(itStaffUser);
        unavailableItStaff.setDepartment(itSupport);
        unavailableItStaff.setEmployeeId("EMP-IT-1");
        unavailableItStaff.setAvailable(false);
        unavailableItStaff = staffRepository.save(unavailableItStaff);

        studentToken = SupabaseTestJwtHelper.mintToken(studentUser, testJwtSecret);
        adminToken = SupabaseTestJwtHelper.mintToken(adminUser, testJwtSecret);
    }

    @Test
    void associatesAuthenticatedStudentMapsNormalizedAiDepartmentAndAssignsAvailableStaff() throws Exception {
        when(aiService.analyzeRequest(anyString(), any(), any())).thenReturn(Map.of(
                "category", "EXAMINATION",
                "priority", "HIGH",
                "urgency", "HIGH",
                "summary", "Student cannot download examination hall ticket.",
                "suggested_department", "Examination Department",
                "reason", "Critical exam hall ticket issue.",
                "risk_level", "HIGH",
                "escalation_required", true
        ));

        // Even if payload specifies otherStudentUser.getId(), backend binds authenticated studentUser
        MvcResult created = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studentId": %d,
                                  "title": "Unable to Download Examination Hall Ticket",
                                  "description": "Hall ticket button shows blank page before exam.",
                                  "category": "ACADEMIC"
                                }
                                """.formatted(otherStudentUser.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value(studentUser.getId()))
                .andExpect(jsonPath("$.studentProfileId").value(studentRecord.getId()))
                .andExpect(jsonPath("$.studentName").value("Dhanunjay"))
                .andExpect(jsonPath("$.studentNumber").value("2400031518"))
                .andExpect(jsonPath("$.departmentId").value(examCell.getId()))
                .andExpect(jsonPath("$.departmentName").value("Examination Cell"))
                .andExpect(jsonPath("$.slaTargetHours").value(12))
                .andExpect(jsonPath("$.staffId").value(availableExamStaff.getId()))
                .andExpect(jsonPath("$.assignedStaffName").value("Exam Officer"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.aiSummary").value("Student cannot download examination hall ticket."))
                .andReturn();

        long reqId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/requests/{id}", reqId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value("Dhanunjay"))
                .andExpect(jsonPath("$.departmentName").value("Examination Cell"))
                .andExpect(jsonPath("$.assignedStaffName").value("Exam Officer"));
    }

    @Test
    void doesNotAssignUnavailableStaffAndKeepsUnmatchedDepartmentUnassignedWithExplanation() throws Exception {
        // Case 1: AI matches "IT Support", but its only staff member is unavailable -> staff stays null
        when(aiService.analyzeRequest(anyString(), any(), any())).thenReturn(Map.of(
                "category", "TECHNICAL",
                "priority", "MEDIUM",
                "urgency", "MEDIUM",
                "summary", "Campus Wi-Fi portal issue.",
                "suggested_department", "Technical Support Office",
                "reason", "Network login issue."
        ));

        MvcResult itRes = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Campus Wi-Fi issue",
                                  "description": "Cannot connect to campus network."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentId").value(itSupport.getId()))
                .andExpect(jsonPath("$.departmentName").value("IT Support"))
                .andExpect(jsonPath("$.staffId").isEmpty())
                .andExpect(jsonPath("$.assignedStaffName").isEmpty())
                .andExpect(jsonPath("$.backendStatus").value("ASSIGNED"))
                .andReturn();

        long itReqId = objectMapper.readTree(itRes.getResponse().getContentAsString()).get("id").asLong();

        // Admin cannot manually assign unavailable staff or auto-assign when none are available
        mockMvc.perform(post("/api/routing/requests/{id}/auto-assign", itReqId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/routing/requests/{id}/assign", itReqId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "departmentId": %d,
                                  "staffId": %d
                                }
                                """.formatted(itSupport.getId(), unavailableItStaff.getId())))
                .andExpect(status().isBadRequest());

        // Case 2: AI suggests a department not present in active DB departments -> retained as Unassigned with explanation
        when(aiService.analyzeRequest(anyString(), any(), any())).thenReturn(Map.of(
                "category", "OTHER",
                "priority", "LOW",
                "urgency", "LOW",
                "summary", "Student requests campus shuttle pass renewal.",
                "suggested_department", "Transport Office",
                "reason", "Shuttle pass falls under campus transport."
        ));

        MvcResult unassignedRes = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Bus pass renewal",
                                  "description": "Need to renew monthly campus shuttle bus pass."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentId").isEmpty())
                .andExpect(jsonPath("$.departmentName").isEmpty())
                .andExpect(jsonPath("$.staffId").isEmpty())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.aiSuggestedDepartment").value("Transport Office"))
                .andExpect(jsonPath("$.aiReason").value(org.hamcrest.Matchers.nullValue()))
                .andReturn();

        long unassignedId = objectMapper.readTree(unassignedRes.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(get("/api/requests/{id}", unassignedId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiReason").value(org.hamcrest.Matchers.containsString("Unassigned")));
    }
}
