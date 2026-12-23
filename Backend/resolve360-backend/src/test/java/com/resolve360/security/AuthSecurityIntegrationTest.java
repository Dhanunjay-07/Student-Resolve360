package com.resolve360.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.resolve360.dto.AuthResponseDTO;
import com.resolve360.dto.UserResponseDTO;
import com.resolve360.model.Profile;
import com.resolve360.model.User;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.repository.UserRepository;
import com.resolve360.service.DashboardService;
import com.resolve360.service.StudentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@DirtiesContext
@TestPropertySource(properties = {
        "spring.datasource.hikari.maximum-pool-size=2",
        "app.security.supabase.url=https://test-project.supabase.co",
        "app.security.supabase.issuer=https://test-project.supabase.co/auth/v1",
        "app.security.supabase.audience=authenticated"
})
class AuthSecurityIntegrationTest {

    private static final String TEST_ISSUER = "https://test-project.supabase.co/auth/v1";
    private static final ECKey TEST_EC_KEY = generateTestEcKey();

    private static ECKey generateTestEcKey() {
        try {
            return new ECKeyGenerator(Curve.P_256)
                    .keyID("test-supabase-es256")
                    .generate();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    @TestConfiguration
    static class TestJwtDecoderConfig {
        @Bean
        @Primary
        JwtDecoder testSupabaseJwtDecoder() {
            DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
            processor.setJWSKeySelector(new JWSVerificationKeySelector<>(
                    JWSAlgorithm.ES256,
                    new ImmutableJWKSet<>(new JWKSet(TEST_EC_KEY.toPublicJWK()))
            ));
            NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    new JwtTimestampValidator(),
                    new JwtIssuerValidator(TEST_ISSUER),
                    token -> {
                        List<String> aud = token.getAudience();
                        if (aud != null && aud.contains("authenticated")) {
                            return OAuth2TokenValidatorResult.success();
                        }
                        return OAuth2TokenValidatorResult.failure(
                                new OAuth2Error("invalid_token", "Invalid audience", null)
                        );
                    }
            ));
            return decoder;
        }
    }

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private ProfileRepository profileRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private SupabaseAuthClient supabaseAuthClient;

    @MockitoBean
    private StudentService studentService;

    @MockitoBean
    private DashboardService dashboardService;

    private MockMvc mockMvc;
    private Map<UUID, Profile> profilesById;
    private Map<String, User> usersByEmail;
    private AtomicLong userIdSeq;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        profilesById = new ConcurrentHashMap<>();
        usersByEmail = new ConcurrentHashMap<>();
        userIdSeq = new AtomicLong(1);

        when(profileRepository.findById(any(UUID.class)))
                .thenAnswer(inv -> Optional.ofNullable(profilesById.get(inv.getArgument(0))));
        when(profileRepository.save(any(Profile.class)))
                .thenAnswer(inv -> {
                    Profile p = inv.getArgument(0);
                    profilesById.put(p.getId(), p);
                    return p;
                });

        when(userRepository.findByAuthUserId(any(UUID.class)))
                .thenAnswer(inv -> {
                    UUID authId = inv.getArgument(0);
                    return usersByEmail.values().stream()
                            .filter(u -> authId.equals(u.getAuthUserId()))
                            .findFirst();
                });
        when(userRepository.findByEmail(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(usersByEmail.get(inv.getArgument(0))));
        when(userRepository.findAll())
                .thenAnswer(inv -> List.copyOf(usersByEmail.values()));
        when(userRepository.save(any(User.class)))
                .thenAnswer(inv -> {
                    User u = inv.getArgument(0);
                    if (u.getId() == null) {
                        u.setId(userIdSeq.getAndIncrement());
                    }
                    usersByEmail.put(u.getEmail(), u);
                    return u;
                });

        when(studentService.getAllStudents()).thenReturn(List.of());
        when(dashboardService.getDashboardStats()).thenReturn(Map.of("totalRequests", 0));
    }

    private String mintSupabaseJwt(
            UUID userId,
            String email,
            Instant expiresAt,
            String issuer,
            String audience,
            Map<String, Object> metadata,
            ECKey signingKey
    ) throws Exception {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .issuer(issuer)
                .audience(audience)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(expiresAt))
                .claim("email", email)
                .claim("role", "authenticated");
        if (metadata != null) {
            claims.claim("user_metadata", metadata);
        }

        SignedJWT signedJwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(signingKey.getKeyID()).build(),
                claims.build()
        );
        signedJwt.sign(new ECDSASigner(signingKey));
        return signedJwt.serialize();
    }

    @Test
    void publicStudentRegistrationDelegatesToSupabaseAndAssignsStudentRole() throws Exception {
        UUID studentUuid = UUID.randomUUID();
        UserResponseDTO dto = new UserResponseDTO(1L, studentUuid, "Student One", "student1@example.com", "9876543210", User.Role.STUDENT, null, null);
        when(supabaseAuthClient.signUpPublicStudent("Student One", "student1@example.com", "Password@123", "9876543210"))
                .thenReturn(new AuthResponseDTO("Registration successful", dto, "supabase-access-token", "Bearer"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Student One",
                                  "email": "student1@example.com",
                                  "password": "Password@123",
                                  "phone": "9876543210",
                                  "role": "ADMIN"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(jsonPath("$.user.authUserId").value(studentUuid.toString()))
                .andExpect(jsonPath("$.accessToken").value("supabase-access-token"));
    }

    @Test
    void loginSupportsValidAndInvalidCredentialsViaSupabaseAuth() throws Exception {
        UUID studentUuid = UUID.randomUUID();
        UserResponseDTO dto = new UserResponseDTO(1L, studentUuid, "Student", "login@example.com", null, User.Role.STUDENT, null, null);
        when(supabaseAuthClient.signInWithPassword("login@example.com", "Secret@123"))
                .thenReturn(new AuthResponseDTO("Login successful", dto, "supabase-jwt", "Bearer"));
        when(supabaseAuthClient.signInWithPassword("login@example.com", "WrongPass"))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid login credentials"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "login@example.com",
                                  "password": "Secret@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(jsonPath("$.accessToken").value("supabase-jwt"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "login@example.com",
                                  "password": "WrongPass"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void supabaseJwtPreventsRoleEscalationFromMetadataAndResolvesMe() throws Exception {
        UUID userUuid = UUID.randomUUID();
        // Even if client-editable user_metadata tries to claim role=ADMIN, server provisions STUDENT.
        String token = mintSupabaseJwt(
                userUuid,
                "escalate@example.com",
                Instant.now().plusSeconds(300),
                TEST_ISSUER,
                "authenticated",
                Map.of("name", "Test Student", "role", "ADMIN"),
                TEST_EC_KEY
        );

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("escalate@example.com"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.authUserId").value(userUuid.toString()));

        assertEquals(User.Role.STUDENT, profilesById.get(userUuid).getRole());

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminProfileCanAccessUsersAndCreateAdminUser() throws Exception {
        UUID adminUuid = UUID.randomUUID();
        Profile adminProfile = new Profile();
        adminProfile.setId(adminUuid);
        adminProfile.setName("Root Admin");
        adminProfile.setEmail("root@example.com");
        adminProfile.setRole(User.Role.ADMIN);
        profilesById.put(adminUuid, adminProfile);

        String adminToken = mintSupabaseJwt(
                adminUuid,
                "root@example.com",
                Instant.now().plusSeconds(300),
                TEST_ISSUER,
                "authenticated",
                null,
                TEST_EC_KEY
        );

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("root@example.com"))
                .andExpect(jsonPath("$[0].role").value("ADMIN"));

        UUID newStaffUuid = UUID.randomUUID();
        User createdStaff = new User();
        createdStaff.setId(99L);
        createdStaff.setAuthUserId(newStaffUuid);
        createdStaff.setName("Staff Member");
        createdStaff.setEmail("staff@example.com");
        createdStaff.setRole(User.Role.STAFF);
        when(supabaseAuthClient.createAdminProvisionedUser(
                "Staff Member", "staff@example.com", "Staff@123", "9876543211", User.Role.STAFF))
                .thenReturn(createdStaff);

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Staff Member",
                                  "email": "staff@example.com",
                                  "password": "Staff@123",
                                  "phone": "9876543211",
                                  "role": "STAFF"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("staff@example.com"))
                .andExpect(jsonPath("$.role").value("STAFF"));
    }

    @Test
    void studentAndStaffAccessRestrictionsAreEnforced() throws Exception {
        UUID studentUuid = UUID.randomUUID();
        Profile studentProfile = new Profile();
        studentProfile.setId(studentUuid);
        studentProfile.setName("Student");
        studentProfile.setEmail("student@example.com");
        studentProfile.setRole(User.Role.STUDENT);
        profilesById.put(studentUuid, studentProfile);

        String studentToken = mintSupabaseJwt(
                studentUuid,
                "student@example.com",
                Instant.now().plusSeconds(300),
                TEST_ISSUER,
                "authenticated",
                null,
                TEST_EC_KEY
        );

        mockMvc.perform(get("/api/students")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dashboard/stats")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        UUID staffUuid = UUID.randomUUID();
        Profile staffProfile = new Profile();
        staffProfile.setId(staffUuid);
        staffProfile.setName("Staff");
        staffProfile.setEmail("staff@example.com");
        staffProfile.setRole(User.Role.STAFF);
        profilesById.put(staffUuid, staffProfile);

        String staffToken = mintSupabaseJwt(
                staffUuid,
                "staff@example.com",
                Instant.now().plusSeconds(300),
                TEST_ISSUER,
                "authenticated",
                null,
                TEST_EC_KEY
        );

        mockMvc.perform(get("/api/dashboard/stats")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/students")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsMissingExpiredAndForgedTokensWith401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());

        UUID someUuid = UUID.randomUUID();
        String expiredToken = mintSupabaseJwt(
                someUuid,
                "expired@example.com",
                Instant.now().minusSeconds(120),
                TEST_ISSUER,
                "authenticated",
                null,
                TEST_EC_KEY
        );
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());

        ECKey wrongKey = generateTestEcKey();
        String forgedToken = mintSupabaseJwt(
                someUuid,
                "forged@example.com",
                Instant.now().plusSeconds(300),
                TEST_ISSUER,
                "authenticated",
                null,
                wrongKey
        );
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + forgedToken))
                .andExpect(status().isUnauthorized());

        String wrongAudienceToken = mintSupabaseJwt(
                someUuid,
                "wrongaud@example.com",
                Instant.now().plusSeconds(300),
                TEST_ISSUER,
                "anon",
                null,
                TEST_EC_KEY
        );
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + wrongAudienceToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void openApiSpecRequiresBearerAuthOnProtectedAndMeEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.security[*].bearerAuth").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.security").isEmpty())
                .andExpect(result -> assertTrue(result.getResponse().getContentAsString().contains("/api/auth/me")));
    }

    @Test
    void linkedInitialAdminUuidResolvesAdminRoleAndAccessesProtectedEndpoints() throws Exception {
        UUID linkedAdminUuid = UUID.fromString("2f96238a-9f3e-4dff-ab1e-2e353aff08ed");
        Profile adminProfile = new Profile();
        adminProfile.setId(linkedAdminUuid);
        adminProfile.setName("System Admin");
        adminProfile.setEmail("resolve360.admin@gmail.com");
        adminProfile.setPhone("9876543210");
        adminProfile.setRole(User.Role.ADMIN);
        profilesById.put(linkedAdminUuid, adminProfile);

        String adminToken = mintSupabaseJwt(
                linkedAdminUuid,
                "resolve360.admin@gmail.com",
                Instant.now().plusSeconds(300),
                TEST_ISSUER,
                "authenticated",
                null,
                TEST_EC_KEY
        );

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authUserId").value("2f96238a-9f3e-4dff-ab1e-2e353aff08ed"))
                .andExpect(jsonPath("$.email").value("resolve360.admin@gmail.com"))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("resolve360.admin@gmail.com"))
                .andExpect(jsonPath("$[0].role").value("ADMIN"));

        mockMvc.perform(get("/api/departments")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/staff")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }
}
