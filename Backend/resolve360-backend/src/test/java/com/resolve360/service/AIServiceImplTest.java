package com.resolve360.service;

import com.resolve360.model.Department;
import com.resolve360.repository.DepartmentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AIServiceImplTest {

    private RestTemplate restTemplate;
    private MockRestServiceServer mockServer;
    private DepartmentRepository departmentRepository;
    private AIServiceImpl aiService;

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate();
        mockServer = MockRestServiceServer.createServer(restTemplate);
        departmentRepository = mock(DepartmentRepository.class);
        aiService = new AIServiceImpl(restTemplate, departmentRepository);
        ReflectionTestUtils.setField(aiService, "aiServiceUrl", "http://localhost:8000");
        ReflectionTestUtils.setField(aiService, "aiServiceInternalSecret", "internal-secret-123");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void analyzeRequestForwardsSupabaseJwtAndInternalSecretAndDepartments() {
        Jwt jwt = Jwt.withTokenValue("supabase-jwt-token")
                .header("alg", "ES256")
                .subject("11111111-1111-1111-1111-111111111111")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));

        Department exam = new Department();
        exam.setId(1L);
        exam.setDepartmentName("Examination Cell");
        exam.setActive(true);
        Department it = new Department();
        it.setId(2L);
        it.setDepartmentName("IT Support");
        it.setActive(true);
        when(departmentRepository.findAll()).thenReturn(List.of(exam, it));

        mockServer.expect(requestTo("http://localhost:8000/ai/analyze"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer supabase-jwt-token"))
                .andExpect(header("X-Internal-Service-Token", "internal-secret-123"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.request_text").value("Hall ticket download fails"))
                .andExpect(jsonPath("$.departments[0]").value("Examination Cell"))
                .andExpect(jsonPath("$.departments[1]").value("IT Support"))
                .andRespond(withSuccess("""
                        {
                          "category": "EXAMINATION",
                          "priority": "HIGH",
                          "urgency": "HIGH",
                          "summary": "Student cannot download examination hall ticket.",
                          "suggested_department": "Examination Cell",
                          "reason": "Affects exam access.",
                          "risk_level": "HIGH",
                          "escalation_required": true
                        }
                        """, MediaType.APPLICATION_JSON));

        Map<String, Object> result = aiService.analyzeRequest("Hall ticket download fails");

        assertEquals("EXAMINATION", result.get("category"));
        assertEquals("Examination Cell", result.get("suggested_department"));
        assertEquals(true, result.get("escalation_required"));
        mockServer.verify();
    }

    @Test
    void triageAndRiskAnalysisAndHealthCallExpectedPythonEndpoints() {
        when(departmentRepository.findAll()).thenReturn(List.of());

        mockServer.expect(requestTo("http://localhost:8000/health"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"status":"ok","service":"Resolve360 AI Service","version":"1.0.0","gemini_configured":false}
                        """, MediaType.APPLICATION_JSON));

        mockServer.expect(requestTo("http://localhost:8000/ai/triage"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Internal-Service-Token", "internal-secret-123"))
                .andExpect(jsonPath("$.request_text").value("Wi-Fi is down in hostel"))
                .andExpect(jsonPath("$.title").value("Network Issue"))
                .andRespond(withSuccess("""
                        {"category":"TECHNICAL","priority":"MEDIUM","urgency":"MEDIUM","summary":"Hostel Wi-Fi outage.","suggested_department":"IT Support","reason":"Network connectivity problem."}
                        """, MediaType.APPLICATION_JSON));

        mockServer.expect(requestTo("http://localhost:8000/ai/risk-analysis"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Internal-Service-Token", "internal-secret-123"))
                .andExpect(jsonPath("$.request_text").value("Urgent medical emergency in block B"))
                .andExpect(jsonPath("$.category").value("HOSTEL"))
                .andRespond(withSuccess("""
                        {"risk_level":"CRITICAL","escalation_required":true,"escalation_recommendation":"Alert hostel warden immediately.","escalation_reason":"Medical emergency."}
                        """, MediaType.APPLICATION_JSON));

        Map<String, Object> health = aiService.checkHealth();
        Map<String, Object> triage = aiService.triageRequest("Wi-Fi is down in hostel", "Network Issue", null);
        Map<String, Object> risk = aiService.analyzeRisk("Urgent medical emergency in block B", null, "HOSTEL", "CRITICAL");

        assertEquals("ok", health.get("status"));
        assertEquals("IT Support", triage.get("suggested_department"));
        assertEquals("CRITICAL", risk.get("risk_level"));
        mockServer.verify();
    }

    @Test
    void translatesUpstreamHttpErrorsAndRejectsBlankInput() {
        ResponseStatusException blankEx = assertThrows(
                ResponseStatusException.class,
                () -> aiService.analyzeRequest("   ")
        );
        assertEquals(HttpStatus.BAD_REQUEST, blankEx.getStatusCode());

        when(departmentRepository.findAll()).thenReturn(List.of());
        mockServer.expect(requestTo("http://localhost:8000/ai/analyze"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"detail\":\"AI service is not configured.\",\"error_code\":\"AI_NOT_CONFIGURED\"}"));

        ResponseStatusException upstreamEx = assertThrows(
                ResponseStatusException.class,
                () -> aiService.analyzeRequest("Need help with fees")
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, upstreamEx.getStatusCode());
        mockServer.verify();
    }
}
