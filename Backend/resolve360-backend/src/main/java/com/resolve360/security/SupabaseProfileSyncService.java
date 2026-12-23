package com.resolve360.security;

import com.resolve360.model.Profile;
import com.resolve360.model.User;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class SupabaseProfileSyncService {

    private final ProfileRepository profileRepository;
    private final UserRepository userRepository;

    public SupabaseProfileSyncService(
            ProfileRepository profileRepository,
            UserRepository userRepository
    ) {
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
    }

    public record AuthenticatedAccount(Profile profile, User user) {
    }

    @Transactional
    public AuthenticatedAccount resolveAuthenticatedAccount(Jwt jwt) {
        UUID authUserId = parseSubjectUuid(jwt.getSubject());
        Optional<Profile> existing = profileRepository.findById(authUserId);
        if (existing.isPresent()) {
            Profile profile = existing.get();
            User user = syncAppUser(profile);
            return new AuthenticatedAccount(profile, user);
        }

        String email = jwt.getClaimAsString("email");
        if (!StringUtils.hasText(email)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated token is missing email claim");
        }
        String normalizedEmail = email.trim().toLowerCase();

        Map<String, Object> metadata = jwt.getClaim("user_metadata");
        String name = extractString(metadata, "name");
        if (!StringUtils.hasText(name)) {
            name = extractString(metadata, "full_name");
        }
        if (!StringUtils.hasText(name)) {
            name = normalizedEmail.split("@")[0];
        }
        String phone = extractString(metadata, "phone");

        // Never read or trust role from client-editable metadata or token claims.
        Profile profile = new Profile();
        profile.setId(authUserId);
        profile.setName(name.trim());
        profile.setEmail(normalizedEmail);
        profile.setPhone(StringUtils.hasText(phone) ? phone.trim() : null);
        profile.setRole(User.Role.STUDENT);
        profile = profileRepository.save(profile);

        User user = syncAppUser(profile);
        return new AuthenticatedAccount(profile, user);
    }

    @Transactional
    public Profile resolveOrProvisionFromJwt(Jwt jwt) {
        return resolveAuthenticatedAccount(jwt).profile();
    }

    @Transactional
    public User upsertProfileAndUser(
            UUID authUserId,
            String name,
            String email,
            String phone,
            User.Role role
    ) {
        String normalizedEmail = email.trim().toLowerCase();
        User.Role resolvedRole = role != null ? role : User.Role.STUDENT;

        Profile profile = profileRepository.findById(authUserId).orElseGet(Profile::new);
        profile.setId(authUserId);
        profile.setName(StringUtils.hasText(name) ? name.trim() : normalizedEmail.split("@")[0]);
        profile.setEmail(normalizedEmail);
        profile.setPhone(StringUtils.hasText(phone) ? phone.trim() : null);
        profile.setRole(resolvedRole);
        profile.setUpdatedAt(LocalDateTime.now());
        if (profile.getCreatedAt() == null) {
            profile.setCreatedAt(LocalDateTime.now());
        }
        profileRepository.save(profile);

        return syncAppUser(profile);
    }

    @Transactional
    public User getAuthenticatedAppUser(Jwt jwt) {
        return resolveAuthenticatedAccount(jwt).user();
    }

    @Transactional
    public User syncAppUser(Profile profile) {
        Optional<User> byAuthId = userRepository.findByAuthUserId(profile.getId());
        if (byAuthId.isPresent()) {
            User existing = byAuthId.get();
            boolean changed = false;
            if (!profile.getEmail().equals(existing.getEmail())) {
                existing.setEmail(profile.getEmail());
                changed = true;
            }
            if (StringUtils.hasText(profile.getName()) && !profile.getName().equals(existing.getName())) {
                existing.setName(profile.getName());
                changed = true;
            }
            if (profile.getPhone() != null && !profile.getPhone().equals(existing.getPhone())) {
                existing.setPhone(profile.getPhone());
                changed = true;
            }
            if (profile.getRole() != existing.getRole()) {
                existing.setRole(profile.getRole());
                changed = true;
            }
            if (changed) {
                existing.setUpdatedAt(LocalDateTime.now());
                existing.setPassword(null);
                return userRepository.save(existing);
            }
            return existing;
        }

        // Link pre-existing unlinked public.users row only when email matches AND role matches,
        // or when explicitly upserted by server-side provisioning.
        Optional<User> byEmail = userRepository.findByEmail(profile.getEmail());
        if (byEmail.isPresent()) {
            User existing = byEmail.get();
            if (existing.getAuthUserId() == null) {
                existing.setAuthUserId(profile.getId());
                existing.setName(profile.getName());
                existing.setPhone(profile.getPhone());
                existing.setRole(profile.getRole());
                existing.setPassword(null);
                existing.setUpdatedAt(LocalDateTime.now());
                return userRepository.save(existing);
            }
        }

        User created = new User();
        created.setAuthUserId(profile.getId());
        created.setName(profile.getName());
        created.setEmail(profile.getEmail());
        created.setPhone(profile.getPhone());
        created.setRole(profile.getRole());
        created.setPassword(null);
        created.setCreatedAt(LocalDateTime.now());
        created.setUpdatedAt(LocalDateTime.now());
        return userRepository.save(created);
    }

    private UUID parseSubjectUuid(String subject) {
        if (!StringUtils.hasText(subject)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token is missing subject");
        }
        try {
            return UUID.fromString(subject.trim());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Supabase user ID in token", ex);
        }
    }

    private String extractString(Map<String, Object> metadata, String key) {
        if (metadata == null) {
            return null;
        }
        Object val = metadata.get(key);
        return val instanceof String s ? s : null;
    }
}
