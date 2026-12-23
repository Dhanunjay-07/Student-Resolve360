package com.resolve360.security;

import com.resolve360.model.User;
import com.resolve360.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bounded short-TTL cache of authoritative user active status and role with explicit eviction on mutations.
 */
@Component
public class ActiveUserStatusCache {

    private static final int MAX_ENTRIES = 10_000;

    public record AuthoritativeUserStatus(Long userId, User.Role role, boolean active) {
    }

    private record CachedEntry(AuthoritativeUserStatus status, long expiresAtMillis) {
    }

    private final UserRepository userRepository;
    private final long ttlMillis;
    private final ConcurrentHashMap<Long, CachedEntry> byUserId = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> emailToUserId = new ConcurrentHashMap<>();

    public ActiveUserStatusCache(
            UserRepository userRepository,
            @Value("${app.security.user-status-cache-ttl-ms:15000}") long ttlMillis
    ) {
        this.userRepository = userRepository;
        this.ttlMillis = Math.max(0L, ttlMillis);
    }

    public AuthoritativeUserStatus resolveAuthoritativeUser(Jwt jwt) {
        if (jwt == null) {
            return null;
        }
        Long userIdClaim = extractUserId(jwt);
        String emailClaim = jwt.getClaimAsString("email");
        String subject = jwt.getSubject() != null ? jwt.getSubject().trim() : null;
        String lookupEmail = StringUtils.hasText(emailClaim)
                ? emailClaim.trim().toLowerCase()
                : (subject != null && subject.contains("@") ? subject.toLowerCase() : null);
        long now = System.currentTimeMillis();

        if (ttlMillis > 0) {
            Long lookupId = userIdClaim != null ? userIdClaim
                    : (StringUtils.hasText(lookupEmail) ? emailToUserId.get(lookupEmail) : null);
            if (lookupId != null) {
                CachedEntry cached = byUserId.get(lookupId);
                if (cached != null && cached.expiresAtMillis() > now) {
                    return cached.status();
                }
            }
        }

        Optional<User> resolved = userIdClaim != null
                ? userRepository.findById(userIdClaim)
                : Optional.empty();
        if (resolved.isEmpty() && StringUtils.hasText(subject)) {
            try {
                UUID authUuid = UUID.fromString(subject);
                resolved = userRepository.findByAuthUserId(authUuid);
            } catch (IllegalArgumentException ignored) {
                // Subject is not a UUID; fall back to email lookup.
            }
        }
        if (resolved.isEmpty() && StringUtils.hasText(lookupEmail)) {
            resolved = userRepository.findByEmail(lookupEmail);
        }
        if (resolved.isEmpty() && StringUtils.hasText(subject)) {
            resolved = userRepository.findByEmail(subject);
        }

        if (resolved.isEmpty()) {
            if (userIdClaim != null) {
                evict(userIdClaim);
            }
            return null;
        }

        User user = resolved.get();
        AuthoritativeUserStatus status = new AuthoritativeUserStatus(
                user.getId(),
                user.getRole() != null ? user.getRole() : User.Role.STUDENT,
                !Boolean.FALSE.equals(user.getActive())
        );

        if (ttlMillis > 0 && user.getId() != null) {
            if (byUserId.size() >= MAX_ENTRIES) {
                byUserId.clear();
                emailToUserId.clear();
            }
            byUserId.put(user.getId(), new CachedEntry(status, now + ttlMillis));
            if (StringUtils.hasText(user.getEmail())) {
                emailToUserId.put(user.getEmail().trim().toLowerCase(), user.getId());
            }
        }
        return status;
    }

    public void evict(Long userId) {
        if (userId != null) {
            byUserId.remove(userId);
        }
    }

    public void evictByEmail(String email) {
        if (StringUtils.hasText(email)) {
            Long id = emailToUserId.remove(email.trim().toLowerCase());
            if (id != null) {
                byUserId.remove(id);
            }
        }
    }

    public void clear() {
        byUserId.clear();
        emailToUserId.clear();
    }

    private Long extractUserId(Jwt jwt) {
        Object claim = jwt.getClaim("userId");
        if (claim instanceof Number number) {
            return number.longValue();
        }
        return null;
    }
}
