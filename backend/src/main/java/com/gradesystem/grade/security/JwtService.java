package com.gradesystem.grade.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
    private final SecretKey key;
    private final long expireMinutes;
    public JwtService(@Value("${app.jwt.secret}") String secret, @Value("${app.jwt.expire-minutes:120}") long expireMinutes) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalStateException("APP_JWT_SECRET 至少需要 32 字节");
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); this.expireMinutes = expireMinutes;
    }
    public String create(Long userId, String username, String userType) {
        Instant now = Instant.now();
        return Jwts.builder().subject(String.valueOf(userId)).claim("username", username).claim("userType", userType)
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(expireMinutes * 60))).signWith(key).compact();
    }
    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}