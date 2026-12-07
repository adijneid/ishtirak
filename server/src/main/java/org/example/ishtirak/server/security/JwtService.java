package org.example.ishtirak.server.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.example.ishtirak.common.user.Role;
import org.example.ishtirak.server.exception.UnauthorizedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Creates and verifies the JSON Web Tokens of the application (signed with HMAC-SHA256).
 * A token carries the user's id (subject), username, role and expiry. Authentication is stateless:
 * nothing is kept on the server, so a token stays valid across restarts until it expires.
 */
@Service
public class JwtService {
    private static final String USERNAME = "username";
    private static final String ROLE = "role";

    private final SecretKey key;
    private final Duration ttl;

    /**
     * @param secret   signing secret (property ishtirak.token.secret), at least 32 characters
     * @param ttlHours hours a token stays valid (property ishtirak.token.ttl-hours)
     * @throws IllegalStateException if the secret is too short to sign with HMAC-SHA256
     */
    public JwtService(@Value("${ishtirak.token.secret}") String secret,
                      @Value("${ishtirak.token.ttl-hours}") long ttlHours) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("ishtirak.token.secret must be at least 32 characters (256 bits) for HS256");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.ttl = Duration.ofHours(ttlHours);
    }

    /**
     * Issues the token given to a user at login.
     *
     * @param userId   id of the user, stored as the subject
     * @param username login name of the user
     * @param role     role of the user at login
     * @return the signed, compact JWT
     */
    public String createToken(Integer userId, String username, Role role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(USERNAME, username)
                .claim(ROLE, role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    /**
     * Checks the signature and the expiry of a token.
     *
     * @param token the JWT sent by the client
     * @return the user described by the token
     * @throws UnauthorizedException 401 TOKEN_EXPIRED if the token is too old,
     *                               401 INVALID_TOKEN if it is malformed or its signature is wrong
     */
    public SessionUser verify(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return new SessionUser(Integer.valueOf(claims.getSubject()), claims.get(USERNAME, String.class),
                    Role.valueOf(claims.get(ROLE, String.class)));
        } catch (ExpiredJwtException e) {
            throw new UnauthorizedException("TOKEN_EXPIRED", "Session expired, please log in again");
        } catch (JwtException | IllegalArgumentException | NullPointerException e) {
            throw new UnauthorizedException("INVALID_TOKEN", "Invalid token, please log in again");
        }
    }
}
