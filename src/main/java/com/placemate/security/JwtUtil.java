package com.placemate.security;

import com.placemate.config.JwtProperties;
import com.placemate.entity.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Creates and verifies JSON Web Tokens (JWT).
 *
 * A JWT is three Base64URL parts: header.payload.signature.
 *  - payload ("claims"): who the token is for and until when (sub, iss, iat, exp, jti, uid, role)
 *  - signature: HMAC-SHA256(header.payload, secretKey). Without the secret key nobody can forge
 *    or modify a token, because any change to the payload breaks the signature.
 * The payload is only encoded, NOT encrypted, so never put secrets (like passwords) in it.
 *
 * Security notes:
 *  - Every parse verifies signature, expiration, issuer and subject. Tokens without an "exp"
 *    claim are rejected (otherwise they would be valid forever).
 *  - Unsigned tokens (alg=none) are rejected because we only accept signed tokens.
 *  - The role stored in the token is informational. In Phase 2C the authorization decision uses
 *    the role loaded from the database for the current request, not this claim.
 */
@Component
public class JwtUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    static final String ISSUER = "placemate";
    static final String CLAIM_USER_ID = "uid";
    static final String CLAIM_ROLE = "role";
    /** HS256 needs a key of at least 256 bits = 32 bytes. */
    static final int MIN_KEY_BYTES = 32;

    private final SecretKey signingKey;
    private final Duration tokenLifetime;
    private final Clock clock;
    private final JwtParser parser;

    /** Used by Spring. @Autowired marks which constructor to use because there are two. */
    @Autowired
    public JwtUtil(JwtProperties properties) {
        this(properties, Clock.systemUTC());
    }

    /** Package-private: lets unit tests inject a fixed Clock to create already-expired tokens. */
    JwtUtil(JwtProperties properties, Clock clock) {
        this.signingKey = buildKey(properties.secret());
        this.tokenLifetime = Duration.ofMinutes(properties.expirationMinutes());
        this.clock = clock;
        // Built once and reused; JwtParser is thread-safe. The parser uses OUR clock for "exp" checks.
        this.parser = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(ISSUER)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    // ------------------------------------------------------------------ create

    /** Creates a signed access token for a user. The subject is the (lower-case) email. */
    public String generateToken(Long userId, String email, UserRole role) {
        Instant now = clock.instant();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(ISSUER)
                .subject(email.toLowerCase(Locale.ROOT))
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_ROLE, role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(tokenLifetime)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    // ------------------------------------------------------------------ verify

    /**
     * Verifies the token completely and returns its claims.
     *
     * @throws io.jsonwebtoken.ExpiredJwtException    token is correctly signed but expired
     * @throws io.jsonwebtoken.security.SignatureException token was modified or signed with another key
     * @throws JwtException                           any other problem (malformed, unsigned, wrong issuer,
     *                                                missing subject or expiry ...)
     */
    public Claims parseClaims(String token) {
        if (token == null || token.isBlank()) {
            throw new MalformedJwtException("Token is empty");
        }
        Claims claims = parser.parseSignedClaims(token).getPayload();
        if (claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new MalformedJwtException("Token has no subject");
        }
        if (claims.getExpiration() == null) {
            throw new MalformedJwtException("Token has no expiration");
        }
        return claims;
    }

    /** True only if the token passes every check in parseClaims. Never throws. */
    public boolean isTokenValid(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Rejected JWT: {}", ex.getMessage());
            return false;
        }
    }

    /** Valid AND issued for exactly this email (compared case-insensitively). */
    public boolean isTokenValid(String token, String expectedEmail) {
        try {
            return expectedEmail != null && parseClaims(token).getSubject().equalsIgnoreCase(expectedEmail);
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Rejected JWT: {}", ex.getMessage());
            return false;
        }
    }

    // ------------------------------------------------------------------ extract (all verify first)

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public Long extractUserId(String token) {
        Number id = parseClaims(token).get(CLAIM_USER_ID, Number.class);
        if (id == null) {
            throw new MalformedJwtException("Token has no user id");
        }
        return id.longValue();
    }

    public UserRole extractRole(String token) {
        String role = parseClaims(token).get(CLAIM_ROLE, String.class);
        try {
            return UserRole.valueOf(role);
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new MalformedJwtException("Token has an invalid role claim");
        }
    }

    public Instant extractExpiration(String token) {
        return parseClaims(token).getExpiration().toInstant();
    }

    /** Lifetime in seconds, returned to clients as "expiresInSeconds". */
    public long getTokenLifetimeSeconds() {
        return tokenLifetime.toSeconds();
    }

    // ------------------------------------------------------------------ key handling

    /** Decodes and checks the secret. Fails fast with a clear message so a weak key can never be used. */
    private static SecretKey buildKey(String base64Secret) {
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(base64Secret.trim());
        } catch (RuntimeException ex) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must be valid Base64 text", ex);
        }
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must decode to at least "
                    + MIN_KEY_BYTES + " bytes (256 bits) but only has " + keyBytes.length);
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
