package com.resolve360.analytics;

import com.resolve360.model.Department;
import com.resolve360.model.Profile;
import com.resolve360.model.RequestAttachment;
import com.resolve360.model.RequestComment;
import com.resolve360.model.RequestHistory;
import com.resolve360.model.Staff;
import com.resolve360.model.Student;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.Task;
import com.resolve360.model.User;
import com.resolve360.repository.DepartmentRepository;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.repository.StaffRepository;
import com.resolve360.repository.StudentRepository;
import com.resolve360.repository.SupportRequestRepository;
import com.resolve360.repository.TaskRepository;
import com.resolve360.repository.UserRepository;
import com.resolve360.security.SupabaseTestJwtHelper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class DashboardAndAnalyticsIntegrationTest {

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedAnalyticsClock() {
            return Clock.fixed(Instant.parse("2026-12-12T06:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private StaffRepository staffRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private SupportRequestRepository supportRequestRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProfileRepository profileRepository;

    @Value("${app.security.supabase.jwt-secret}")
    private String testJwtSecret;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private User adminUser;
    private User staffUserA;
    private User studentUser;
    private Department deptA;
    private Department deptB;
    private Department deptEmpty;

    @BeforeEach
    void seedScopedDataset() {
        taskRepository.deleteAll();
        supportRequestRepository.deleteAll();
        staffRepository.deleteAll();
        studentRepository.deleteAll();
        profileRepository.deleteAll();

        String suffix = UUID.randomUUID().toString().substring(0, 6);
        adminUser = createUser("adm." + suffix + "@test.edu", User.Role.ADMIN);
        staffUserA = createUser("stfa." + suffix + "@test.edu", User.Role.STAFF);
        User staffUserB = createUser("stfb." + suffix + "@test.edu", User.Role.STAFF);
        studentUser = createUser("stu." + suffix + "@test.edu", User.Role.STUDENT);

        Student stuProfile = new Student();
        stuProfile.setUser(studentUser);
        stuProfile.setStudentId("STU-" + suffix);
        stuProfile = studentRepository.save(stuProfile);

        deptA = createDepartment("Academic Support " + suffix);
        deptB = createDepartment("IT Infrastructure " + suffix);
        deptEmpty = createDepartment("Zero Ticket Unit " + suffix);

        Staff staffA = new Staff();
        staffA.setUser(staffUserA);
        staffA.setDepartment(deptA);
        staffA.setEmployeeId("STF-A-" + suffix);
        staffA = staffRepository.save(staffA);

        Staff staffB = new Staff();
        staffB.setUser(staffUserB);
        staffB.setDepartment(deptB);
        staffB.setEmployeeId("STF-B-" + suffix);
        staffB = staffRepository.save(staffB);

        // Dept A (5 tickets across July, Sept, Dec; covers 5 statuses)
        saveRequest(stuProfile, deptA, staffA, SupportRequest.Status.SUBMITTED, LocalDateTime.of(2026, 7, 1, 0, 0, 0));
        saveRequest(stuProfile, deptA, staffA, SupportRequest.Status.ANALYZING, LocalDateTime.of(2026, 7, 15, 12, 0, 0));
        saveRequest(stuProfile, deptA, null, SupportRequest.Status.ASSIGNED, LocalDateTime.of(2026, 9, 10, 8, 30, 0));
        saveRequest(stuProfile, deptA, staffA, SupportRequest.Status.IN_PROGRESS, LocalDateTime.of(2026, 12, 5, 9, 0, 0));
        saveRequest(stuProfile, deptA, staffA, SupportRequest.Status.RESOLVED, LocalDateTime.of(2026, 12, 12, 5, 0, 0));

        // Dept B (3 tickets — outside Staff A scope; 1 before the 6-month window)
        saveRequest(stuProfile, deptB, staffB, SupportRequest.Status.WAITING, LocalDateTime.of(2026, 6, 30, 23, 59, 59));
        saveRequest(stuProfile, deptB, staffB, SupportRequest.Status.CLOSED, LocalDateTime.of(2026, 9, 20, 14, 0, 0));
        saveRequest(stuProfile, deptB, null, SupportRequest.Status.ESCALATED, LocalDateTime.of(2026, 12, 1, 10, 0, 0));

        // Unassigned (department == null, staff == null — visible to Admin only)
        saveRequest(stuProfile, null, null, SupportRequest.Status.SUBMITTED, LocalDateTime.of(2026, 12, 2, 11, 0, 0));

        // Tasks in Dept A (2) and Dept B (1)
        saveTask(deptA, staffA, stuProfile, Task.TaskStatus.PENDING);
        saveTask(deptA, staffA, stuProfile, Task.TaskStatus.COMPLETED);
        saveTask(deptB, staffB, stuProfile, Task.TaskStatus.IN_PROGRESS);
    }

    @Test
    void dashboardStatsEnforceRoleIsolationCountAllEightStatusesAndAvoidFullEntityLoads() throws Exception {
        String adminJwt = SupabaseTestJwtHelper.mintToken(adminUser, testJwtSecret);
        String staffJwt = SupabaseTestJwtHelper.mintToken(staffUserA, testJwtSecret);
        String studentJwt = SupabaseTestJwtHelper.mintToken(studentUser, testJwtSecret);

        // Student -> 403, Unauthenticated -> 401
        mockMvc.perform(get("/api/dashboard/stats").header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/stats"))
                .andExpect(status().isUnauthorized());

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();

        // Admin sees organization-wide counts across ALL 8 statuses (total 9 requests, 3 tasks)
        mockMvc.perform(get("/api/dashboard/stats").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests").value(9))
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.submittedRequests").value(2))
                .andExpect(jsonPath("$.analyzingRequests").value(1))
                .andExpect(jsonPath("$.assignedRequests").value(1))
                .andExpect(jsonPath("$.inProgressRequests").value(1))
                .andExpect(jsonPath("$.waitingRequests").value(1))
                .andExpect(jsonPath("$.resolvedRequests").value(1))
                .andExpect(jsonPath("$.closedRequests").value(1))
                .andExpect(jsonPath("$.escalatedRequests").value(1))
                .andExpect(jsonPath("$.pendingTasks").value(1))
                .andExpect(jsonPath("$.completedTasks").value(1))
                .andExpect(jsonPath("$.inProgressTasks").value(1))
                .andExpect(jsonPath("$.blockedTasks").value(0));

        assertNoRequestOrTaskEntityLoads(stats, "Admin dashboard stats");

        stats.clear();

        // Staff A sees ONLY Dept A / Staff A scope (5 requests, 2 tasks), never Dept B or Unassigned
        mockMvc.perform(get("/api/dashboard/stats").header("Authorization", "Bearer " + staffJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests").value(5))
                .andExpect(jsonPath("$.totalTasks").value(2))
                .andExpect(jsonPath("$.submittedRequests").value(1))
                .andExpect(jsonPath("$.analyzingRequests").value(1))
                .andExpect(jsonPath("$.assignedRequests").value(1))
                .andExpect(jsonPath("$.inProgressRequests").value(1))
                .andExpect(jsonPath("$.waitingRequests").value(0))
                .andExpect(jsonPath("$.resolvedRequests").value(1))
                .andExpect(jsonPath("$.closedRequests").value(0))
                .andExpect(jsonPath("$.escalatedRequests").value(0))
                .andExpect(jsonPath("$.pendingTasks").value(1))
                .andExpect(jsonPath("$.completedTasks").value(1))
                .andExpect(jsonPath("$.inProgressTasks").value(0));

        assertNoRequestOrTaskEntityLoads(stats, "Staff dashboard stats");
    }

    @Test
    void analyticsOverviewSupportsAdminOrgAndDeptFilterEnforcesStaffScopeAndReturnsRollingSixMonthsAndUnassigned() throws Exception {
        String adminJwt = SupabaseTestJwtHelper.mintToken(adminUser, testJwtSecret);
        String staffJwt = SupabaseTestJwtHelper.mintToken(staffUserA, testJwtSecret);
        String studentJwt = SupabaseTestJwtHelper.mintToken(studentUser, testJwtSecret);

        // Unauthorized access checks
        mockMvc.perform(get("/api/analytics/overview")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/analytics/overview").header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isForbidden());

        // Invalid departmentId returns safe 400 validation error
        mockMvc.perform(get("/api/analytics/overview?departmentId=-1").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/analytics/overview?departmentId=999999").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isBadRequest());

        // Staff cannot expand scope via departmentId to Dept B or nonexistent dept
        mockMvc.perform(get("/api/analytics/overview?departmentId=" + deptB.getId())
                        .header("Authorization", "Bearer " + staffJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/analytics/overview?departmentId=999999")
                        .header("Authorization", "Bearer " + staffJwt))
                .andExpect(status().isForbidden());

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();

        // Admin org-wide analytics: 6 rolling months 2026-07..2026-12, zero-filled, Unassigned bucket included, totals reconcile
        MvcResult adminOrgRes = mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalRequests").value(9))
                .andExpect(jsonPath("$.filters.scope").value("ORGANIZATION"))
                .andExpect(jsonPath("$.filters.departmentId").isEmpty())
                .andExpect(jsonPath("$.monthlyTrends.length()").value(6))
                .andExpect(jsonPath("$.monthlyTrends[0].month").value("2026-07"))
                .andExpect(jsonPath("$.monthlyTrends[0].submitted").value(2))
                .andExpect(jsonPath("$.monthlyTrends[0].resolved").value(0))
                .andExpect(jsonPath("$.monthlyTrends[1].month").value("2026-08"))
                .andExpect(jsonPath("$.monthlyTrends[1].submitted").value(0))
                .andExpect(jsonPath("$.monthlyTrends[2].month").value("2026-09"))
                .andExpect(jsonPath("$.monthlyTrends[2].submitted").value(2))
                .andExpect(jsonPath("$.monthlyTrends[3].month").value("2026-10"))
                .andExpect(jsonPath("$.monthlyTrends[3].submitted").value(0))
                .andExpect(jsonPath("$.monthlyTrends[4].month").value("2026-11"))
                .andExpect(jsonPath("$.monthlyTrends[4].submitted").value(0))
                .andExpect(jsonPath("$.monthlyTrends[5].month").value("2026-12"))
                .andExpect(jsonPath("$.monthlyTrends[5].submitted").value(4))
                .andReturn();

        assertNoRequestOrTaskEntityLoads(stats, "Analytics overview");

        JsonNode adminJson = objectMapper.readTree(adminOrgRes.getResponse().getContentAsString());
        List<JsonNode> deptDist = new java.util.ArrayList<>();
        adminJson.get("departmentDistribution").forEach(deptDist::add);
        long distSum = deptDist.stream().mapToLong(n -> n.get("requestCount").asLong()).sum();
        assertEquals(9L, distSum, "Department distribution must reconcile with totalRequests");
        assertTrue(deptDist.stream().anyMatch(n -> n.get("departmentId").isNull()
                && "Unassigned".equals(n.get("departmentName").asString())
                && n.get("requestCount").asLong() == 1L));
        assertTrue(deptDist.stream().anyMatch(n -> n.get("departmentId").asLong() == deptEmpty.getId()
                && n.get("requestCount").asLong() == 0L));

        // Admin filtered by Dept A
        mockMvc.perform(get("/api/analytics/overview?departmentId=" + deptA.getId())
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalRequests").value(5))
                .andExpect(jsonPath("$.filters.scope").value("DEPARTMENT"))
                .andExpect(jsonPath("$.filters.departmentId").value(deptA.getId()))
                .andExpect(jsonPath("$.monthlyTrends[0].submitted").value(2))
                .andExpect(jsonPath("$.monthlyTrends[2].submitted").value(1))
                .andExpect(jsonPath("$.monthlyTrends[5].submitted").value(2))
                .andExpect(jsonPath("$.departmentDistribution.length()").value(1))
                .andExpect(jsonPath("$.departmentDistribution[0].requestCount").value(5));

        // Staff A unscoped and self-department analytics both stay strictly within Dept A
        mockMvc.perform(get("/api/analytics/overview").header("Authorization", "Bearer " + staffJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalRequests").value(5))
                .andExpect(jsonPath("$.filters.scope").value("STAFF_SCOPE"))
                .andExpect(jsonPath("$.departmentDistribution.length()").value(1))
                .andExpect(jsonPath("$.departmentDistribution[0].departmentId").value(deptA.getId()))
                .andExpect(jsonPath("$.departmentDistribution[0].requestCount").value(5));

        mockMvc.perform(get("/api/analytics/overview?departmentId=" + deptA.getId())
                        .header("Authorization", "Bearer " + staffJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalRequests").value(5))
                .andExpect(jsonPath("$.filters.scope").value("DEPARTMENT"));
    }

    private User createUser(String email, User.Role role) {
        UUID authId = UUID.randomUUID();
        Profile profile = new Profile();
        profile.setId(authId);
        profile.setName("Analytics " + role.name());
        profile.setEmail(email);
        profile.setRole(role);
        profileRepository.save(profile);

        User u = new User();
        u.setAuthUserId(authId);
        u.setName("Analytics " + role.name());
        u.setEmail(email);
        u.setRole(role);
        u.setActive(true);
        return userRepository.save(u);
    }

    private Department createDepartment(String name) {
        Department d = new Department();
        d.setDepartmentName(name);
        d.setActive(true);
        return departmentRepository.save(d);
    }

    private void saveRequest(
            Student student,
            Department dept,
            Staff staff,
            SupportRequest.Status status,
            LocalDateTime createdAt
    ) {
        SupportRequest r = new SupportRequest();
        r.setStudent(student);
        r.setDepartment(dept);
        r.setStaff(staff);
        r.setTitle("Ticket " + status.name());
        r.setDescription("Analytics test payload");
        r.setPriority("MEDIUM");
        r.setStatus(status);
        r.setCreatedAt(createdAt);
        r.setTicketCode("ANA-" + UUID.randomUUID().toString().substring(0, 8));
        supportRequestRepository.save(r);
    }

    private void saveTask(Department dept, Staff staff, Student stu, Task.TaskStatus status) {
        SupportRequest req = supportRequestRepository.findByDepartmentId(dept.getId()).get(0);
        Task t = new Task();
        t.setSupportRequest(req);
        t.setDepartment(dept);
        t.setStaff(staff);
        t.setTitle("Task " + status.name());
        t.setStatus(status);
        taskRepository.save(t);
    }

    private void assertNoRequestOrTaskEntityLoads(Statistics stats, String context) {
        assertEquals(0L, stats.getEntityStatistics(SupportRequest.class.getName()).getLoadCount(),
                context + " must not hydrate SupportRequest entities");
        assertEquals(0L, stats.getEntityStatistics(Task.class.getName()).getLoadCount(),
                context + " must not hydrate Task entities");
        assertEquals(0L, stats.getEntityStatistics(RequestComment.class.getName()).getLoadCount(),
                context + " must not hydrate RequestComment entities");
        assertEquals(0L, stats.getEntityStatistics(RequestHistory.class.getName()).getLoadCount(),
                context + " must not hydrate RequestHistory entities");
        assertEquals(0L, stats.getEntityStatistics(RequestAttachment.class.getName()).getLoadCount(),
                context + " must not hydrate RequestAttachment entities");
        assertTrue(stats.getPrepareStatementCount() <= 12L,
                context + " must execute bounded aggregate queries without N+1 queries (actual: "
                        + stats.getPrepareStatementCount() + ")");
    }
}
