package com.resolve360.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Enforces authoritative database active-account and role status across all authenticated endpoints.
 */
public class ActiveUserEnforcementFilter extends OncePerRequestFilter {

    private static final Set<String> PUBLIC_EXACT_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/logout",
            "/api/settings/public",
            "/swagger-ui.html"
    );

    private static final List<String> PUBLIC_PREFIXES = List.of(
            "/swagger-ui/",
            "/v3/api-docs"
    );

    private final ActiveUserStatusCache statusCache;

    public ActiveUserEnforcementFilter(ActiveUserStatusCache statusCache) {
        this.statusCache = statusCache;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path == null) {
            return false;
        }
        if (PUBLIC_EXACT_PATHS.contains(path)) {
            return true;
        }
        for (String prefix : PUBLIC_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof ResolvedJwtAuthenticationToken resolved && resolved.getResolvedUser() != null) {
            if (Boolean.FALSE.equals(resolved.getResolvedUser().getActive())) {
                SecurityContextHolder.clearContext();
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.getWriter().write(
                        "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"User account is inactive\"}"
                );
                return;
            }
        } else if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            ActiveUserStatusCache.AuthoritativeUserStatus status =
                    statusCache.resolveAuthoritativeUser(jwtAuth.getToken());
            if (status != null) {
                if (!status.active()) {
                    SecurityContextHolder.clearContext();
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write(
                            "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"User account is inactive\"}"
                    );
                    return;
                }

                JwtAuthenticationToken authoritativeAuth = new JwtAuthenticationToken(
                        jwtAuth.getToken(),
                        List.of(new SimpleGrantedAuthority("ROLE_" + status.role().name())),
                        jwtAuth.getName()
                );
                authoritativeAuth.setDetails(jwtAuth.getDetails());
                SecurityContextHolder.getContext().setAuthentication(authoritativeAuth);
            }
        }

        filterChain.doFilter(request, response);
    }
}
