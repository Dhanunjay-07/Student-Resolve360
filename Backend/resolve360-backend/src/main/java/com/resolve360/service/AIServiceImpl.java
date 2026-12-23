package com.resolve360.service;

import com.resolve360.model.Department;
import com.resolve360.repository.DepartmentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AIServiceImpl implements AIService {

    private final RestTemplate restTemplate;
    private final DepartmentRepository departmentRepository;

    @Value("${ai.service.url:http://localhost:8000}")
    private String aiServiceUrl;

    @Value("${ai.service.internal-secret:}")
    private String aiServiceInternalSecret;

    public AIServiceImpl(
            RestTemplate restTemplate,
            DepartmentRepository departmentRepository
    ) {
        this.restTemplate = restTemplate;
        this.departmentRepository = departmentRepository;
    }

    @Override
    public Map<String, Object> analyzeRequest(String requestText) {
        return analyzeRequest(requestText, null, null);
    }

    @Override
    public Map<String, Object> analyzeRequest(String requestText, String title, List<String> departments) {
        Map<String, Object> payload = buildAnalysisPayload(requestText, title, departments);
        return postToAiService("/ai/analyze", payload);
    }

    @Override
    public Map<String, Object> triageRequest(String requestText, String title, List<String> departments) {
        Map<String, Object> payload = buildAnalysisPayload(requestText, title, departments);
        return postToAiService("/ai/triage", payload);
    }

    @Override
    public Map<String, Object> analyzeRisk(String requestText, String title, String category, String priority) {
        String trimmedText = requireRequestText(requestText);
        Map<String, Object> payload = new HashMap<>();
        payload.put("request_text", trimmedText);
        if (StringUtils.hasText(title)) {
            payload.put("title", title.trim());
        }
        if (StringUtils.hasText(category)) {
            payload.put("category", category.trim());
        }
        if (StringUtils.hasText(priority)) {
            payload.put("priority", priority.trim());
        }
        return postToAiService("/ai/risk-analysis", payload);
    }

    @Override
    public Map<String, Object> checkHealth() {
        return exchange("/health", HttpMethod.GET, null);
    }

    private Map<String, Object> buildAnalysisPayload(String requestText, String title, List<String> departments) {
        String trimmedText = requireRequestText(requestText);
        Map<String, Object> payload = new HashMap<>();
        payload.put("request_text", trimmedText);
        if (StringUtils.hasText(title)) {
            payload.put("title", title.trim());
        }

        List<Department> activeDepartments = departmentRepository.findAll().stream()
                .filter(dept -> Boolean.TRUE.equals(dept.getActive()))
                .filter(dept -> StringUtils.hasText(dept.getDepartmentName()))
                .toList();

        List<String> resolvedDepartments = resolveDepartments(departments, activeDepartments);
        if (!resolvedDepartments.isEmpty()) {
            payload.put("departments", resolvedDepartments);
        }
        Map<String, String> departmentCodes = resolveDepartmentCodes(activeDepartments);
        if (!departmentCodes.isEmpty()) {
            payload.put("department_codes", departmentCodes);
        }
        return payload;
    }

    private List<String> resolveDepartments(
            List<String> requestedDepartments,
            List<Department> activeDepartments
    ) {
        if (requestedDepartments != null && !requestedDepartments.isEmpty()) {
            List<String> cleaned = requestedDepartments.stream()
                    .filter(StringUtils::hasText)
                    .map(String::trim)
                    .distinct()
                    .toList();
            if (!cleaned.isEmpty()) {
                return cleaned;
            }
        }
        return activeDepartments.stream()
                .map(Department::getDepartmentName)
                .map(String::trim)
                .distinct()
                .toList();
    }

    private Map<String, String> resolveDepartmentCodes(List<Department> activeDepartments) {
        Map<String, String> codeMap = new LinkedHashMap<>();
        for (Department dept : activeDepartments) {
            if (StringUtils.hasText(dept.getCode()) && StringUtils.hasText(dept.getDepartmentName())) {
                codeMap.put(dept.getCode().trim().toUpperCase(), dept.getDepartmentName().trim());
            }
        }
        return codeMap;
    }

    private String requireRequestText(String requestText) {
        if (!StringUtils.hasText(requestText)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "requestText must not be blank");
        }
        return requestText.trim();
    }

    private Map<String, Object> postToAiService(String path, Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        attachServiceAuthHeaders(headers);
        return exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers));
    }

    private void attachServiceAuthHeaders(HttpHeaders headers) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            headers.setBearerAuth(jwtAuth.getToken().getTokenValue());
        }
        if (StringUtils.hasText(aiServiceInternalSecret)) {
            headers.set("X-Internal-Service-Token", aiServiceInternalSecret.trim());
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Map<String, Object> exchange(String path, HttpMethod method, HttpEntity<?> entity) {
        String baseUrl = aiServiceUrl.endsWith("/")
                ? aiServiceUrl.substring(0, aiServiceUrl.length() - 1)
                : aiServiceUrl;
        String url = baseUrl + path;

        try {
            ResponseEntity<Map> response = restTemplate.exchange(url, method, entity, Map.class);
            return response.getBody();
        } catch (RestClientResponseException ex) {
            HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
            if (status == null) {
                status = HttpStatus.BAD_GATEWAY;
            }
            String message = StringUtils.hasText(ex.getResponseBodyAsString())
                    ? ex.getResponseBodyAsString()
                    : "AI service returned status " + ex.getStatusCode().value();
            throw new ResponseStatusException(status, message, ex);
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service is currently unavailable",
                    ex
            );
        }
    }
}
