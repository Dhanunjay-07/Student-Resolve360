package com.resolve360.security;

import com.resolve360.model.User;
import com.resolve360.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class CurrentUserService {

    private final UserRepository userRepository;
    private final SupabaseProfileSyncService profileSyncService;

    @Autowired
    public CurrentUserService(
            UserRepository userRepository,
            SupabaseProfileSyncService profileSyncService
    ) {
        this.userRepository = userRepository;
        this.profileSyncService = profileSyncService;
    }

    public CurrentUserService(UserRepository userRepository) {
        this(userRepository, null);
    }

    public User requireCurrentUser(Authentication authentication) {
        User user = resolveUser(authentication);
        if (Boolean.FALSE.equals(user.getActive())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User account is inactive");
        }
        return user;
    }

    private User resolveUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        if (authentication instanceof ResolvedJwtAuthenticationToken resolved && resolved.getResolvedUser() != null) {
            return resolved.getResolvedUser();
        }

        if (authentication.getPrincipal() instanceof Jwt jwt) {
            if (profileSyncService != null) {
                User synced = profileSyncService.getAuthenticatedAppUser(jwt);
                if (synced != null) {
                    return synced;
                }
            }

            if (jwt.getSubject() != null && !jwt.getSubject().isBlank()) {
                try {
                    UUID authUserId = UUID.fromString(jwt.getSubject().trim());
                    User byAuthId = userRepository.findByAuthUserId(authUserId).orElse(null);
                    if (byAuthId != null) {
                        return byAuthId;
                    }
                } catch (IllegalArgumentException ignored) {
                    // Subject is not a UUID; fall through to email or numeric lookup.
                }
            }

            Object userIdClaim = jwt.getClaim("userId");
            if (userIdClaim instanceof Number num) {
                return userRepository.findById(num.longValue())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session invalid"));
            }

            String email = jwt.getClaimAsString("email");
            if (email == null || email.isBlank()) {
                email = jwt.getSubject();
            }
            if (email != null && !email.isBlank()) {
                return userRepository.findByEmail(email.trim().toLowerCase())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session invalid"));
            }
        }

        String name = authentication.getName();
        if (name != null && !name.isBlank()) {
            return userRepository.findByEmail(name)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session invalid"));
        }

        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
}
