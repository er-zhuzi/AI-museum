package com.museum.auth;

import com.museum.config.MuseumProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

@Component
public class TokenService {

    private final SecretKey key;
    private final int days;

    public TokenService(MuseumProperties properties) {
        this.key = Keys.hmacShaKeyFor(properties.jwtSecret().getBytes(StandardCharsets.UTF_8));
        this.days = properties.tokenDays();
    }

    public String issue(Role role, long id) {
        return Jwts.builder()
                .subject(String.valueOf(id))
                .claim("role", role.name())
                .expiration(Date.from(Instant.now().plus(days, ChronoUnit.DAYS)))
                .signWith(key)
                .compact();
    }

    /** 令牌无效或过期时返回 null */
    public AuthUser parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return new AuthUser(Long.parseLong(claims.getSubject()), Role.valueOf(claims.get("role", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
