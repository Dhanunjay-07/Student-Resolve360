package com.resolve360.config;

import com.resolve360.security.ActiveUserEnforcementFilter;
import com.resolve360.security.ActiveUserStatusCache;
import com.resolve360.security.SupabaseJwtAuthenticationConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    JwtDecoder jwtDecoder(SupabaseProperties properties) {
        NimbusJwtDecoder decoder;

        if (StringUtils.hasText(properties.getJwtSecret())) {
            byte[] secretBytes = properties.getJwtSecret().getBytes(StandardCharsets.UTF_8);
            SecretKey key = new SecretKeySpec(secretBytes, "HmacSHA256");
            decoder = NimbusJwtDecoder.withSecretKey(key)
                    .macAlgorithm(MacAlgorithm.HS256)
                    .build();
        } else {
            String jwksUri = StringUtils.hasText(properties.getJwksUri())
                    ? properties.getJwksUri()
                    : properties.getUrl().replaceAll("/$", "") + "/auth/v1/.well-known/jwks.json";
            decoder = NimbusJwtDecoder.withJwkSetUri(jwksUri)
                    .jwsAlgorithms(algorithms -> {
                        algorithms.add(SignatureAlgorithm.ES256);
                        algorithms.add(SignatureAlgorithm.RS256);
                    })
                    .build();
        }

        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(new JwtTimestampValidator());

        if (StringUtils.hasText(properties.getIssuer())) {
            validators.add(new JwtIssuerValidator(properties.getIssuer()));
        }

        if (StringUtils.hasText(properties.getAudience())) {
            String expectedAudience = properties.getAudience().trim();
            validators.add(token -> {
                List<String> audiences = token.getAudience();
                if (audiences != null && audiences.contains(expectedAudience)) {
                    return OAuth2TokenValidatorResult.success();
                }
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Token audience is invalid", null)
                );
            });
        }

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SupabaseJwtAuthenticationConverter jwtAuthenticationConverter,
            ActiveUserStatusCache activeUserStatusCache
    ) throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/api/auth/register",
                                "/api/auth/login",
                                "/api/auth/logout",
                                "/api/settings/public",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**"
                        ).permitAll()

                        .requestMatchers("/api/auth/me").authenticated()

                        .requestMatchers(HttpMethod.GET, "/api/departments/**")
                        .hasAnyRole("STUDENT", "STAFF", "ADMIN")

                        .requestMatchers(HttpMethod.GET, "/api/staff/**")
                        .hasAnyRole("STAFF", "ADMIN")

                        .requestMatchers("/api/settings/**")
                        .hasRole("ADMIN")

                        .requestMatchers(
                                "/api/users/**",
                                "/api/departments/**",
                                "/api/staff/**"
                        ).hasRole("ADMIN")

                        .requestMatchers("/api/students/**")
                        .hasAnyRole("STUDENT", "ADMIN")

                        .requestMatchers(
                                "/api/routing/**",
                                "/api/tasks/**",
                                "/api/workflow/**",
                                "/api/resolutions/**",
                                "/api/dashboard/stats",
                                "/api/analytics/**"
                        ).hasAnyRole("STAFF", "ADMIN")

                        .anyRequest().authenticated()
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write(
                                    "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Valid Supabase Bearer token is required\"}"
                            );
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpStatus.FORBIDDEN.value());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write(
                                    "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"You do not have permission to access this resource\"}"
                            );
                        })
                )
                .oauth2ResourceServer(resourceServer ->
                        resourceServer.jwt(jwt ->
                                jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                )
                .addFilterAfter(
                        new ActiveUserEnforcementFilter(activeUserStatusCache),
                        BearerTokenAuthenticationFilter.class
                );

        return http.build();
    }
}
