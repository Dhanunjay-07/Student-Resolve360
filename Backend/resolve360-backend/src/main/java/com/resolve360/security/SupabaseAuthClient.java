package com.resolve360.security;

import com.resolve360.config.SupabaseProperties;
import com.resolve360.dto.AuthResponseDTO;
import com.resolve360.dto.UserResponseDTO;
import com.resolve360.model.User;
import com.resolve360.repository.ProfileRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class SupabaseAuthClient {

    private static final Logger log = LoggerFactory.getLogger(SupabaseAuthClient.class);

    private final RestTemplate restTemplate;
    private final SupabaseProperties properties;
    private final SupabaseProfileSyncService profileSyncService;
    private final ProfileRepository profileRepository;
    private final ObjectMapper objectMapper;

    public SupabaseAuthClient(
            RestTemplate restTemplate,
            SupabaseProperties properties,
            SupabaseProfileSyncService profileSyncService,
            ProfileRepository profileRepository,
            ObjectMapper objectMapper
    ) {
        this.restTemplate = restTemplate;
        this.properties = properties;
        this.profileSyncService = profileSyncService;
        this.profileRepository = profileRepository;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    void logConfigurationStatus() {
        log.info(
                "Supabase Auth client initialized: urlConfigured={}, anonKeyConfigured={}, adminProvisioningConfigured={}",
                hasRealValue(properties.getUrl()),
                hasRealValue(properties.getAnonKey()),
                isAdminProvisioningConfigured()
        );
    }

    public boolean isAdminProvisioningConfigured() {
        return hasRealValue(properties.getUrl())
                && hasRealValue(properties.getServiceRoleKey());
    }

    public AuthResponseDTO signUpPublicStudent(String name, String email, String password, String phone) {
        requireAnonConfig();
        String normalizedEmail = requireEmail(email);
        if (!StringUtils.hasText(password)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is required");
        }

        Map<String, Object> metadata = new HashMap<>();
        if (StringUtils.hasText(name)) {
            metadata.put("name", name.trim());
        }
        if (StringUtils.hasText(phone)) {
            metadata.put("phone", phone.trim());
        }

        Map<String, Object> body = new HashMap<>();
        body.put("email", normalizedEmail);
        body.put("password", password);
        body.put("data", metadata);

        JsonNode json = exchangeSupabase(
                "/auth/v1/signup",
                HttpMethod.POST,
                properties.getAnonKey(),
                null,
                body
        );

        UUID authUserId = extractUserId(json);
        User user = profileSyncService.upsertProfileAndUser(
                authUserId,
                name,
                normalizedEmail,
                phone,
                User.Role.STUDENT
        );

        String accessToken = textOrNull(json, "access_token");
        String refreshToken = textOrNull(json, "refresh_token");
        Long expiresIn = json.hasNonNull("expires_in") ? json.get("expires_in").asLong() : null;
        String message = StringUtils.hasText(accessToken)
                ? "Registration successful"
                : "Registration successful. Please confirm your email before signing in.";

        return new AuthResponseDTO(
                message,
                UserResponseDTO.from(user),
                accessToken,
                StringUtils.hasText(accessToken) ? "Bearer" : null,
                refreshToken,
                expiresIn
        );
    }

    public AuthResponseDTO signInWithPassword(String email, String password) {
        requireAnonConfig();
        String normalizedEmail = requireEmail(email);
        if (!StringUtils.hasText(password)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is required");
        }

        Map<String, Object> body = Map.of(
                "email", normalizedEmail,
                "password", password
        );

        JsonNode json = exchangeSupabase(
                "/auth/v1/token?grant_type=password",
                HttpMethod.POST,
                properties.getAnonKey(),
                null,
                body
        );

        UUID authUserId = extractUserId(json);
        JsonNode userNode = json.path("user");
        JsonNode metadata = userNode.path("user_metadata");
        String metaName = metadata.hasNonNull("name") ? metadata.get("name").asString() : null;
        String metaPhone = metadata.hasNonNull("phone") ? metadata.get("phone").asString() : null;

        User.Role role = profileRepository.findById(authUserId)
                .map(p -> p.getRole())
                .orElse(User.Role.STUDENT);

        User user = profileSyncService.upsertProfileAndUser(
                authUserId,
                metaName,
                normalizedEmail,
                metaPhone,
                role
        );

        String accessToken = textOrNull(json, "access_token");
        String refreshToken = textOrNull(json, "refresh_token");
        Long expiresIn = json.hasNonNull("expires_in") ? json.get("expires_in").asLong() : null;

        return new AuthResponseDTO(
                "Login successful",
                UserResponseDTO.from(user),
                accessToken,
                "Bearer",
                refreshToken,
                expiresIn
        );
    }

    public void signOut(String accessToken) {
        if (!StringUtils.hasText(accessToken) || !StringUtils.hasText(properties.getAnonKey())) {
            return;
        }
        try {
            exchangeSupabase(
                    "/auth/v1/logout",
                    HttpMethod.POST,
                    properties.getAnonKey(),
                    accessToken,
                    Map.of()
            );
        } catch (ResponseStatusException ignored) {
            // Logout should remain idempotent even if the token is already expired.
        }
    }

    public User createAdminProvisionedUser(
            String name,
            String email,
            String password,
            String phone,
            User.Role role
    ) {
        requireServiceRoleConfig();
        String normalizedEmail = requireEmail(email);
        if (!StringUtils.hasText(password) || password.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters");
        }

        String adminKey = properties.getServiceRoleKey().trim();
        Map<String, Object> metadata = new HashMap<>();
        if (StringUtils.hasText(name)) {
            metadata.put("name", name.trim());
        }
        if (StringUtils.hasText(phone)) {
            metadata.put("phone", phone.trim());
        }

        Map<String, Object> body = new HashMap<>();
        body.put("email", normalizedEmail);
        body.put("password", password);
        body.put("email_confirm", true);
        body.put("user_metadata", metadata);

        JsonNode json = exchangeSupabase(
                "/auth/v1/admin/users",
                HttpMethod.POST,
                adminKey,
                resolveAdminBearerToken(adminKey),
                body
        );

        UUID authUserId = extractUserId(json);
        try {
            return profileSyncService.upsertProfileAndUser(
                    authUserId,
                    name,
                    normalizedEmail,
                    phone,
                    role != null ? role : User.Role.STUDENT
            );
        } catch (RuntimeException ex) {
            deleteAuthUserSafely(authUserId);
            throw ex;
        }
    }

    public void deleteAuthUser(UUID authUserId) {
        if (authUserId == null || !isAdminProvisioningConfigured()) {
            return;
        }
        String adminKey = properties.getServiceRoleKey().trim();
        exchangeSupabase(
                "/auth/v1/admin/users/" + authUserId,
                HttpMethod.DELETE,
                adminKey,
                resolveAdminBearerToken(adminKey),
                null
        );
    }

    private void deleteAuthUserSafely(UUID authUserId) {
        try {
            deleteAuthUser(authUserId);
        } catch (RuntimeException cleanupEx) {
            log.warn("Failed to roll back Supabase Auth user {}: {}", authUserId, cleanupEx.getMessage());
        }
    }

    private void requireAnonConfig() {
        if (!hasRealValue(properties.getUrl()) || !hasRealValue(properties.getAnonKey())) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Supabase Auth is not configured (missing SUPABASE_URL or SUPABASE_ANON_KEY)"
            );
        }
    }

    private void requireServiceRoleConfig() {
        if (!isAdminProvisioningConfigured()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Supabase Admin Auth is not configured (missing SUPABASE_URL or SUPABASE_SERVICE_ROLE_KEY)"
            );
        }
    }

    private static boolean hasRealValue(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String trimmed = value.trim();
        return !trimmed.startsWith("${")
                && !trimmed.startsWith("your_")
                && !"change_me".equalsIgnoreCase(trimmed);
    }

    private static String resolveAdminBearerToken(String key) {
        if (!StringUtils.hasText(key)) {
            return null;
        }
        String trimmed = key.trim();
        // New Supabase secret keys (sb_secret_...) must ONLY be sent in the apikey header.
        if (trimmed.startsWith("sb_")) {
            return null;
        }
        // Legacy JWT service_role tokens (3 dot-separated segments) require Authorization: Bearer.
        return trimmed.chars().filter(ch -> ch == '.').count() == 2 ? trimmed : null;
    }

    private String requireEmail(String email) {
        if (!StringUtils.hasText(email)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        return email.trim().toLowerCase();
    }

    private JsonNode exchangeSupabase(
            String path,
            HttpMethod method,
            String apiKey,
            String bearerToken,
            Object body
    ) {
        String baseUrl = properties.getUrl().endsWith("/")
                ? properties.getUrl().substring(0, properties.getUrl().length() - 1)
                : properties.getUrl();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("apikey", apiKey);
        if (StringUtils.hasText(bearerToken)) {
            headers.setBearerAuth(bearerToken);
        }

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    baseUrl + path,
                    method,
                    new HttpEntity<>(body, headers),
                    String.class
            );
            String raw = response.getBody();
            if (!StringUtils.hasText(raw)) {
                return objectMapper.createObjectNode();
            }
            return objectMapper.readTree(raw);
        } catch (RestClientResponseException ex) {
            HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
            if (status == null) {
                status = HttpStatus.BAD_GATEWAY;
            }
            if (status == HttpStatus.BAD_REQUEST && path.contains("grant_type=password")) {
                status = HttpStatus.UNAUTHORIZED;
            }
            String message = extractSupabaseError(ex.getResponseBodyAsString(), status);
            if (path.contains("/admin/users")
                    && (status == HttpStatus.UNPROCESSABLE_CONTENT
                    || status.value() == 422
                    || (message != null && message.toLowerCase().contains("already")))) {
                status = HttpStatus.CONFLICT;
            }
            throw new ResponseStatusException(status, message, ex);
        }
    }

    private String extractSupabaseError(String rawBody, HttpStatus status) {
        if (!StringUtils.hasText(rawBody)) {
            return status.getReasonPhrase();
        }
        try {
            JsonNode node = objectMapper.readTree(rawBody);
            for (String field : new String[]{"msg", "message", "error_description", "error"}) {
                if (node.hasNonNull(field) && StringUtils.hasText(node.get(field).asString())) {
                    return node.get(field).asString();
                }
            }
        } catch (Exception ignored) {
            // Fall through to status reason
        }
        return status.getReasonPhrase();
    }

    private UUID extractUserId(JsonNode json) {
        String idText = textOrNull(json, "id");
        if (!StringUtils.hasText(idText)) {
            idText = textOrNull(json.path("user"), "id");
        }
        if (!StringUtils.hasText(idText)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Supabase Auth response did not include a user id"
            );
        }
        try {
            return UUID.fromString(idText);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Invalid UUID returned by Supabase Auth",
                    ex
            );
        }
    }

    private String textOrNull(JsonNode node, String field) {
        return node != null && node.hasNonNull(field) ? node.get(field).asString() : null;
    }
}
