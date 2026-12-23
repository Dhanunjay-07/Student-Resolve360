package com.resolve360.security;

import com.resolve360.model.Profile;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SupabaseJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final SupabaseProfileSyncService profileSyncService;

    public SupabaseJwtAuthenticationConverter(SupabaseProfileSyncService profileSyncService) {
        this.profileSyncService = profileSyncService;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        SupabaseProfileSyncService.AuthenticatedAccount account =
                profileSyncService.resolveAuthenticatedAccount(jwt);
        Profile profile = account.profile();
        List<GrantedAuthority> authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + profile.getRole().name())
        );
        return new ResolvedJwtAuthenticationToken(jwt, authorities, profile.getEmail(), account.user());
    }
}
