package com.resolve360.analytics;

import com.resolve360.model.Department;
import com.resolve360.model.Profile;
import com.resolve360.model.RequestLifecycleEvent;
import com.resolve360.model.Staff;
import com.resolve360.model.Student;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.SystemSettings;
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
import com.resolve360.repository.SystemSettingsRepository;
import com.resolve360.repository.TaskRepository;
import com.resolve360.repository.UserRepository;
import com.resolve360.security.SupabaseTestJwtHelper;
import com.resolve360.service.DashboardService;
import com.resolve360.service.RoutingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LifecycleAndSlaIntegrationTest {

    static class MutableUtcClock extends Clock {
        private final AtomicReference<Instant> current =
                new AtomicReference<>(Instant.parse("2026-12-01T08:00:00Z"));

        void setInstant(String iso) {
            current.set(Instant.parse(iso));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }

    @TestConfiguration
    static class MutableClockConfig {
        @Bean
        @Primary
        MutableUtcClock mutableAnalyticsClock() {
            return new MutableUtcClock();
        }
    }

    @Autowired
    private MutableUtcClock mutableClock;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private StaffRepository staffRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private SupportRequestRepository supportRequestRepository;

    @Autowired
    private RequestLifecycleEventRepository lifecycleEventRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private RequestHistoryRepository requestHistoryRepository;

    @Autowired
    private RequestCommentRepository requestCommentRepository;

    @Autowired
    private RequestAttachmentRepository requestAttachmentRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private SystemSettingsRepository systemSettingsRepository;

    @Autowired
    private RoutingService routingService;

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private ProfileRepository profileRepository;

    @Value("${app.security.supabase.jwt-secret}")
    private String testJwtSecret;

    private User adminUser;
    private User staffUserA;
    private Staff staffA;
    private User studentUser;
    private Department deptFastSla;
    private Department deptNoSla;

    @BeforeEach
    void setUp() {
        mutableClock.setInstant("2026-12-01T08:00:00Z");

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

        SystemSettings settings = systemSettingsRepository.findById(1L).orElseGet(SystemSettings::new);
        settings.setId(1L);
        settings.setDefaultSlaHours(36);
        systemSettingsRepository.save(settings);

        String suffix = UUID.randomUUID().toString().substring(0, 6);
        adminUser = createUser("adm." + suffix + "@test.edu", User.Role.ADMIN, "Admin User");
        staffUserA = createUser("stf." + suffix + "@test.edu", User.Role.STAFF, "Staff Responder");
        studentUser = createUser("stu." + suffix + "@test.edu", User.Role.STUDENT, "Student Requester");

        deptFastSla = createDepartment("Fast SLA Dept " + suffix, 12);
        deptNoSla = createDepartment("Default SLA Dept " + suffix, null);

        staffA = new Staff();
        staffA.setUser(staffUserA);
        staffA.setDepartment(deptFastSla);
        staffA.setEmployeeId("EMP-" + suffix);
        staffA.setDesignation("Support Lead");
        staffA.setAvailable(true);
        staffA = staffRepository.save(staffA);

        Student student = new Student();
        student.setUser(studentUser);
        student.setStudentId("STU-" + suffix);
        studentRepository.save(student);
    }

    @Test
    void legacyZeroArgDashboardStatsIsBlockedInProduction() {
        assertThrows(UnsupportedOperationException.class, () -> dashboardService.getDashboardStats());
    }

    @Test
    void firstResponseIgnoresStudentInternalAndRoutingEventsAndNeverOverwrites() throws Exception {
        String studentJwt = SupabaseTestJwtHelper.mintToken(studentUser, testJwtSecret);
        String staffJwt = SupabaseTestJwtHelper.mintToken(staffUserA, testJwtSecret);
        String adminJwt = SupabaseTestJwtHelper.mintToken(adminUser, testJwtSecret);

        mutableClock.setInstant("2026-12-02T10:00:00Z");
        Long req1Id = createRequestViaApi(studentJwt, deptFastSla.getId(), "Hall ticket missing");

        // Student comment and internal Staff note must NOT trigger first_responded_at
        mutableClock.setInstant("2026-12-02T11:00:00Z");
        postComment(req1Id, studentJwt, "Any update?", false);
        postComment(req1Id, staffJwt, "Internal triage note", true);

        // Automated routing/staff assignment must NOT trigger first_responded_at or overwrite SLA snapshot
        mutableClock.setInstant("2026-12-02T11:30:00Z");
        routingService.assignStaff(req1Id, staffA.getId());

        SupportRequest afterExcludedEvents = supportRequestRepository.findById(req1Id).orElseThrow();
        assertNull(afterExcludedEvents.getFirstRespondedAt());
        assertEquals(12, afterExcludedEvents.getSlaTargetHours());

        // First public Staff comment sets first_responded_at = 2026-12-02T12:00:00 (2.0h after creation)
        mutableClock.setInstant("2026-12-02T12:00:00Z");
        postComment(req1Id, staffJwt, "Checking your hall ticket now.", false);

        // Later Admin public comment must NOT overwrite first_responded_at
        mutableClock.setInstant("2026-12-02T16:00:00Z");
        postComment(req1Id, adminJwt, "Follow-up from admin.", false);

        SupportRequest afterSecondReply = supportRequestRepository.findById(req1Id).orElseThrow();
        assertEquals(LocalDateTime.of(2026, 12, 2, 12, 0, 0), afterSecondReply.getFirstRespondedAt());

        // Second request: Admin public comment sets first_responded_at directly (+4.0h)
        mutableClock.setInstant("2026-12-03T08:00:00Z");
        Long req2Id = createRequestViaApi(studentJwt, deptNoSla.getId(), "Scholarship delay");
        mutableClock.setInstant("2026-12-03T12:00:00Z");
        postComment(req2Id, adminJwt, "Admin checking scholarship batch.", false);

        // Third request: Staff direct status transition into IN_PROGRESS sets first_responded_at (+6.0h)
        mutableClock.setInstant("2026-12-04T08:00:00Z");
        Long req3Id = createRequestViaApi(studentJwt, deptFastSla.getId(), "Portal timeout");
        mutableClock.setInstant("2026-12-04T14:00:00Z");
        mockMvc.perform(patch("/api/requests/" + req3Id + "/status")
                        .header("Authorization", "Bearer " + staffJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\",\"remarks\":\"Investigating logs\"}"))
                .andExpect(status().isOk());

        SupportRequest req3 = supportRequestRepository.findById(req3Id).orElseThrow();
        assertEquals(LocalDateTime.of(2026, 12, 4, 14, 0, 0), req3.getFirstRespondedAt());

        // Fourth request: NO first response yet (must be ignored by average)
        mutableClock.setInstant("2026-12-05T08:00:00Z");
        createRequestViaApi(studentJwt, null, "Unresponded ticket");

        // Verify average first response = (2 + 4 + 6) / 3 = 4.0 hrs with sampleCount = 3
        mockMvc.perform(get("/api/analytics/overview").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstResponse.averageHours").value(4.0))
                .andExpect(jsonPath("$.firstResponse.sampleCount").value(3))
                .andExpect(jsonPath("$.firstResponse.unit").value("HOURS"))
                .andExpect(jsonPath("$.sla.eligibleResolvedCount").value(0))
                .andExpect(jsonPath("$.sla.compliancePercentage").isEmpty());
    }

    @Test
    void slaSnapshotIsolationMultipleResolutionCyclesDeduplicationAndMonthlyResolvedEvents() throws Exception {
        String studentJwt = SupabaseTestJwtHelper.mintToken(studentUser, testJwtSecret);
        String staffJwt = SupabaseTestJwtHelper.mintToken(staffUserA, testJwtSecret);
        String adminJwt = SupabaseTestJwtHelper.mintToken(adminUser, testJwtSecret);

        // Request 1: Dept Fast SLA (12h) created 2026-12-01T08:00 -> slaDueAt = 2026-12-01T20:00
        mutableClock.setInstant("2026-12-01T08:00:00Z");
        Long req1Id = createRequestViaApi(studentJwt, deptFastSla.getId(), "Urgent lab issue");

        // Request 2: Dept No SLA -> inherits org default 36h -> slaDueAt = 2026-12-02T20:00
        Long req2Id = createRequestViaApi(studentJwt, deptNoSla.getId(), "Library renewal");

        // Change Department SLA and Org default AFTER creation — historical snapshots must NOT change!
        deptFastSla.setSlaHours(48);
        departmentRepository.save(deptFastSla);
        SystemSettings settings = systemSettingsRepository.findById(1L).orElseThrow();
        settings.setDefaultSlaHours(72);
        systemSettingsRepository.save(settings);

        SupportRequest snap1 = supportRequestRepository.findById(req1Id).orElseThrow();
        SupportRequest snap2 = supportRequestRepository.findById(req2Id).orElseThrow();
        assertEquals(12, snap1.getSlaTargetHours());
        assertEquals(36, snap2.getSlaTargetHours());

        // Resolve Request 1 within 12h deadline (Cycle 1) at 2026-12-01T14:00
        mutableClock.setInstant("2026-12-01T14:00:00Z");
        mockMvc.perform(post("/api/resolutions/requests/" + req1Id + "/resolve")
                        .header("Authorization", "Bearer " + staffJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Initial fix\"}"))
                .andExpect(status().isOk());

        // Duplicate resolve call must NOT create duplicate RESOLVED lifecycle event or overwrite resolvedAt
        mutableClock.setInstant("2026-12-01T15:00:00Z");
        mockMvc.perform(post("/api/resolutions/requests/" + req1Id + "/resolve")
                        .header("Authorization", "Bearer " + staffJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Retry resolve\"}"))
                .andExpect(status().isOk());

        assertEquals(1L, lifecycleEventRepository.countBySupportRequestIdAndEventType(
                req1Id, RequestLifecycleEvent.EventType.RESOLVED));

        // Reopen Request 1 -> preserves firstRespondedAt & cycle 1 RESOLVED event, clears resolvedAt
        mutableClock.setInstant("2026-12-01T18:00:00Z");
        mockMvc.perform(post("/api/resolutions/requests/" + req1Id + "/reopen")
                        .header("Authorization", "Bearer " + staffJwt))
                .andExpect(status().isOk());

        SupportRequest reopened = supportRequestRepository.findById(req1Id).orElseThrow();
        assertNotNull(reopened.getFirstRespondedAt());
        assertNull(reopened.getResolvedAt());
        assertEquals(1L, lifecycleEventRepository.countBySupportRequestIdAndEventType(
                req1Id, RequestLifecycleEvent.EventType.RESOLVED));
        assertEquals(1L, lifecycleEventRepository.countBySupportRequestIdAndEventType(
                req1Id, RequestLifecycleEvent.EventType.REOPENED));

        // Resolve Request 1 again AFTER 12h deadline -> Cycle 2 RESOLVED (breached) + Close preserves resolvedAt
        mutableClock.setInstant("2026-12-02T02:00:00Z");
        mockMvc.perform(post("/api/resolutions/requests/" + req1Id + "/resolve")
                        .header("Authorization", "Bearer " + staffJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Final fix\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/resolutions/requests/" + req1Id + "/close")
                        .header("Authorization", "Bearer " + staffJwt))
                .andExpect(status().isOk());

        List<RequestLifecycleEvent> req1Events =
                lifecycleEventRepository.findBySupportRequestIdOrderByOccurredAtAsc(req1Id);
        assertEquals(4, req1Events.size());
        assertEquals(RequestLifecycleEvent.EventType.RESOLVED, req1Events.get(0).getEventType());
        assertEquals(1, req1Events.get(0).getCycleNumber());
        assertEquals(Boolean.TRUE, req1Events.get(0).getSlaMet());
        assertEquals(RequestLifecycleEvent.EventType.REOPENED, req1Events.get(1).getEventType());
        assertEquals(RequestLifecycleEvent.EventType.RESOLVED, req1Events.get(2).getEventType());
        assertEquals(2, req1Events.get(2).getCycleNumber());
        assertEquals(Boolean.FALSE, req1Events.get(2).getSlaMet());
        assertEquals(RequestLifecycleEvent.EventType.CLOSED, req1Events.get(3).getEventType());

        SupportRequest closedReq1 = supportRequestRepository.findById(req1Id).orElseThrow();
        assertEquals(LocalDateTime.of(2026, 12, 2, 2, 0, 0), closedReq1.getResolvedAt());

        // Resolve Request 2 within 36h SLA at 2026-12-02T10:00 -> SLA met!
        mutableClock.setInstant("2026-12-02T10:00:00Z");
        mockMvc.perform(post("/api/resolutions/requests/" + req2Id + "/resolve")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Renewed\"}"))
                .andExpect(status().isOk());

        // Request 3 created unassigned at 2026-12-01T08:00 (uses org 72h -> due 2026-12-04T08:00)
        mutableClock.setInstant("2026-12-01T08:00:00Z");
        createRequestViaApi(studentJwt, null, "Overdue unassigned ticket");

        // Request 4 created unassigned at 2026-12-05T08:00 (due 2026-12-08T08:00 -> still within SLA at 2026-12-06)
        mutableClock.setInstant("2026-12-05T08:00:00Z");
        createRequestViaApi(studentJwt, null, "Within SLA unassigned ticket");

        // Evaluate SLA & monthly trends at 2026-12-06T12:00Z:
        // Resolved: req1 (breached) + req2 (met) => eligible=2, within=1, beyond=1, compliance=50.0
        // Unresolved: req3 (overdue) + req4 (withinSla) => overdueOpen=1, withinSlaOpen=1
        // 2026-12 genuine RESOLVED lifecycle events = 3 (req1 cycle 1 + req1 cycle 2 + req2 cycle 1)
        mutableClock.setInstant("2026-12-06T12:00:00Z");
        mockMvc.perform(get("/api/analytics/overview").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalRequests").value(4))
                .andExpect(jsonPath("$.sla.eligibleResolvedCount").value(2))
                .andExpect(jsonPath("$.sla.resolvedWithinSlaCount").value(1))
                .andExpect(jsonPath("$.sla.resolvedBeyondSlaCount").value(1))
                .andExpect(jsonPath("$.sla.compliancePercentage").value(50.0))
                .andExpect(jsonPath("$.sla.overdueOpenCount").value(1))
                .andExpect(jsonPath("$.sla.withinSlaOpenCount").value(1))
                .andExpect(jsonPath("$.monthlyTrends[5].month").value("2026-12"))
                .andExpect(jsonPath("$.monthlyTrends[5].submitted").value(4))
                .andExpect(jsonPath("$.monthlyTrends[5].resolved").value(3));

        // Admin Unassigned filter works; Staff Unassigned filter returns 403
        mockMvc.perform(get("/api/analytics/overview?unassigned=true")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filters.scope").value("UNASSIGNED"))
                .andExpect(jsonPath("$.summary.totalRequests").value(2))
                .andExpect(jsonPath("$.departmentDistribution[0].departmentName").value("Unassigned"))
                .andExpect(jsonPath("$.departmentDistribution[0].requestCount").value(2));

        mockMvc.perform(get("/api/analytics/overview?unassigned=true")
                        .header("Authorization", "Bearer " + staffJwt))
                .andExpect(status().isForbidden());
    }

    private Long createRequestViaApi(String jwt, Long deptId, String title) throws Exception {
        String body = deptId != null
                ? """
                  {"title":"%s","description":"Detailed issue description","departmentId":%d,"runAiTriage":false}
                  """.formatted(title, deptId)
                : """
                  {"title":"%s","description":"Detailed issue description","runAiTriage":false}
                  """.formatted(title);
        MvcResult result = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    private void postComment(Long requestId, String jwt, String text, boolean isInternal) throws Exception {
        mockMvc.perform(post("/api/requests/" + requestId + "/comments")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"%s","isInternal":%s}
                                """.formatted(text, isInternal)))
                .andExpect(status().isCreated());
    }

    private User createUser(String email, User.Role role, String name) {
        UUID authId = UUID.randomUUID();
        Profile profile = new Profile();
        profile.setId(authId);
        profile.setName(name);
        profile.setEmail(email);
        profile.setRole(role);
        profileRepository.save(profile);

        User u = new User();
        u.setAuthUserId(authId);
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(true);
        return userRepository.save(u);
    }

    private Department createDepartment(String name, Integer slaHours) {
        Department d = new Department();
        d.setDepartmentName(name);
        d.setSlaHours(slaHours);
        d.setActive(true);
        return departmentRepository.save(d);
    }
}
