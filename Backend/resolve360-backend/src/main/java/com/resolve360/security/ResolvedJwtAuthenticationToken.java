package com.resolve360.security;

import com.resolve360.model.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;

public class ResolvedJwtAuthenticationToken extends JwtAuthenticationToken {

    private final User resolvedUser;

    public ResolvedJwtAuthenticationToken(
            Jwt jwt,
            Collection<? extends GrantedAuthority> authorities,
            String name,
            User resolvedUser
    ) {
        super(jwt, authorities, name);
        this.resolvedUser = resolvedUser;
    }

    public User getResolvedUser() {
        return resolvedUser;
    }
}
