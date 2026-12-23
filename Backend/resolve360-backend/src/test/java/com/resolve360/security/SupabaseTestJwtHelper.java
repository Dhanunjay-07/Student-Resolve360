package com.resolve360.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.resolve360.model.User;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public final class SupabaseTestJwtHelper {

    public static final String TEST_ISSUER = "https://test.supabase.co/auth/v1";
    public static final String TEST_AUDIENCE = "authenticated";

    private SupabaseTestJwtHelper() {
    }

    public static String mintToken(User user, String secret) throws Exception {
        UUID subject = user.getAuthUserId() != null ? user.getAuthUserId() : UUID.randomUUID();
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(subject.toString())
                .issuer(TEST_ISSUER)
                .audience(List.of(TEST_AUDIENCE))
                .claim("email", user.getEmail())
                .claim("role", "authenticated")
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(3600)))
                .build();

        SignedJWT signed = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        signed.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return signed.serialize();
    }
}
