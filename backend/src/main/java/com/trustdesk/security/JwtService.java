package com.trustdesk.security;

import java.time.Duration;
import java.time.Instant;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final Duration TOKEN_LIFETIME = Duration.ofHours(8);

    private final SecretKey signingKey;

    public JwtService(@Value("${trustdesk.security.jwt-secret}") String encodedSecret) {
        byte[] keyBytes = Decoders.BASE64.decode(encodedSecret);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must be a Base64-encoded key of at least 32 bytes");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String issueToken(String email, String role) {
        Instant issuedAt = Instant.now();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(java.util.Date.from(issuedAt))
                .expiration(java.util.Date.from(issuedAt.plus(TOKEN_LIFETIME)))
                .signWith(signingKey)
                .compact();
    }

    public TokenIdentity parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String subject = claims.getSubject();
        String role = claims.get("role", String.class);
        if (subject == null || role == null) {
            throw new IllegalArgumentException("JWT is missing required identity claims");
        }
        return new TokenIdentity(subject, role);
    }

    public record TokenIdentity(String email, String role) {
    }
}
