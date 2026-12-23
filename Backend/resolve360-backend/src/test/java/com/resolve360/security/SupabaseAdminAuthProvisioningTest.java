package com.resolve360.security;

import com.resolve360.config.SupabaseProperties;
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
import com.resolve360.service.AIService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:supabase_admin_prov_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;NON_KEYWORDS=YEAR,USER,VALUE",
        "app.security.supabase.url=https://omdrqyissakghnltbvzg.supabase.co",
        "app.security.supabase.service-role-key=sb_secret_test_key_value"
})
class SupabaseAdminAuthProvisioningTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private SupabaseProperties supabaseProperties;

    @Autowired
    private SupabaseAuthClient supabaseAuthClient;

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

    private MockRestServiceServer mockServer;
    private Department examDept;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        mockServer = MockRestServiceServer.bindTo(restTemplate).build();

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

        examDept = new Department();
        examDept.setCode("EXAM");
        examDept.setDepartmentName("Examination Department");
        examDept.setActive(true);
        examDept = departmentRepository.save(examDept);

        User adminUser = profileSyncService.upsertProfileAndUser(
                UUID.randomUUID(), "System Admin", "admin@prov-test.edu", "9876543210", User.Role.ADMIN
        );
        adminToken = SupabaseTestJwtHelper.mintToken(adminUser, testJwtSecret);
    }

    @Test
    void secretKeyUsesApikeyHeaderOnlyAndCreatesFullStaffProfileLinkedToDepartment() throws Exception {
        UUID provisionedUuid = UUID.randomUUID();
        mockServer.expect(requestTo("https://omdrqyissakghnltbvzg.supabase.co/auth/v1/admin/users"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("apikey", "sb_secret_test_key_value"))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andExpect(MockRestRequestMatchers.jsonPath("$.email").value("kavya.staff@prov-test.edu"))
                .andExpect(MockRestRequestMatchers.jsonPath("$.email_confirm").value(true))
                .andRespond(withSuccess("""
                        {
                          "id": "%s",
                          "email": "kavya.staff@prov-test.edu"
                        }
                        """.formatted(provisionedUuid), MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Kavya Staff",
                                  "email": "kavya.staff@prov-test.edu",
                                  "password": "StaffPass@123",
                                  "phone": "9988776655",
                                  "role": "STAFF",
                                  "departmentId": %d,
                                  "staffId": "STF-7001",
                                  "jobTitle": "Exam Coordinator",
                                  "available": false
                                }
                                """.formatted(examDept.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authUserId").value(provisionedUuid.toString()))
                .andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.staffId").value("STF-7001"))
                .andExpect(jsonPath("$.departmentId").value(examDept.getId()))
                .andExpect(jsonPath("$.departmentName").value("Examination Department"))
                .andExpect(jsonPath("$.jobTitle").value("Exam Coordinator"))
                .andExpect(jsonPath("$.available").value(false));

        mockServer.verify();

        assertTrue(profileRepository.findById(provisionedUuid).isPresent());
        Staff savedStaff = staffRepository.findByEmployeeId("STF-7001").orElseThrow();
        assertEquals(examDept.getId(), savedStaff.getDepartment().getId());
        assertFalse(savedStaff.getAvailable());
    }

    @Test
    void legacyServiceRoleJwtIncludesBearerAndApikeyHeaders() throws Exception {
        String legacyJwt = "eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoic2VydmljZV9yb2xlIn0.sig";
        supabaseProperties.setServiceRoleKey(legacyJwt);

        UUID provisionedUuid = UUID.randomUUID();
        mockServer.expect(requestTo("https://omdrqyissakghnltbvzg.supabase.co/auth/v1/admin/users"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("apikey", legacyJwt))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + legacyJwt))
                .andRespond(withSuccess("""
                        {
                          "id": "%s",
                          "email": "legacy.staff@prov-test.edu"
                        }
                        """.formatted(provisionedUuid), MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Legacy Key Staff",
                                  "email": "legacy.staff@prov-test.edu",
                                  "password": "StaffPass@123",
                                  "role": "STAFF",
                                  "departmentId": %d,
                                  "staffId": "STF-7002",
                                  "jobTitle": "Officer",
                                  "available": true
                                }
                                """.formatted(examDept.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.staffId").value("STF-7002"));

        mockServer.verify();
    }

    @Test
    void missingServiceRoleKeyReturns503AndPlaceholderIsRejected() throws Exception {
        supabaseProperties.setServiceRoleKey("");
        assertFalse(supabaseAuthClient.isAdminProvisioningConfigured());

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Blocked Staff",
                                  "email": "blocked.staff@prov-test.edu",
                                  "password": "StaffPass@123",
                                  "role": "STAFF",
                                  "departmentId": %d,
                                  "staffId": "STF-7003",
                                  "jobTitle": "Officer"
                                }
                                """.formatted(examDept.getId())))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", Matchers.containsString("missing SUPABASE_URL or SUPABASE_SERVICE_ROLE_KEY")));

        supabaseProperties.setServiceRoleKey("your_supabase_service_role_key");
        assertFalse(supabaseAuthClient.isAdminProvisioningConfigured());
    }

    @Test
    void duplicateCheckRunsBeforeSupabaseCallAndDeletesAuthUserOnDownstreamFailure() throws Exception {
        // Pre-populate duplicate email -> Supabase HTTP endpoint must never be called
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Dup Admin",
                                  "email": "admin@prov-test.edu",
                                  "password": "StaffPass@123",
                                  "role": "STAFF",
                                  "departmentId": %d,
                                  "staffId": "STF-7004"
                                }
                                """.formatted(examDept.getId())))
                .andExpect(status().isConflict());

        // Verify rollback helper issues DELETE /auth/v1/admin/users/{uuid} cleanly
        UUID orphanId = UUID.randomUUID();
        mockServer.expect(requestTo("https://omdrqyissakghnltbvzg.supabase.co/auth/v1/admin/users/" + orphanId))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("apikey", "sb_secret_test_key_value"))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andRespond(withNoContent());

        supabaseAuthClient.deleteAuthUser(orphanId);
        mockServer.verify();
    }
}
