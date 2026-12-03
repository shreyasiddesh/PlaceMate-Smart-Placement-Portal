package com.placemate.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.placemate.config.JwtProperties;
import com.placemate.entity.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

/**
 * Pure unit test (no Spring context, no database). The test is in the same package as JwtUtil
 * so it can use the package-private constructor that accepts a fixed Clock.
 */
class JwtUtilTest {

    private static final String SECRET = secret(48, 1);
    private static final String OTHER_SECRET = secret(48, 99);
    private static final String EMAIL = "student1@placemate.test";

    private final JwtUtil jwtUtil = new JwtUtil(new JwtProperties(SECRET, 60));

    private static String secret(int length, int seed) {
        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) {
            bytes[i] = (byte) (i * 7 + seed);
        }
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static SecretKey key(String base64) {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64));
    }

    /** Builds a correctly signed token that is missing/altering one claim, to test our extra checks. */
    private static String signedToken(String issuer, String subject, Date expiration, String role) {
        var builder = Jwts.builder().claim("uid", 1L);
        if (issuer != null) {
            builder.issuer(issuer);
        }
        if (subject != null) {
            builder.subject(subject);
        }
        if (expiration != null) {
            builder.expiration(expiration);
        }
        if (role != null) {
            builder.claim("role", role);
        }
        return builder.signWith(key(SECRET), Jwts.SIG.HS256).compact();
    }

    private static Date inOneHour() {
        return Date.from(Instant.now().plus(Duration.ofHours(1)));
    }

    // ------------------------------------------------------------------ generation

    @Test
    void generatedTokenHasThreePartsAndExpectedClaims() {
        String token = jwtUtil.generateToken(42L, "Student1@PlaceMate.test", UserRole.STUDENT);

        assertThat(token.split("\\.")).hasSize(3);
        Claims claims = jwtUtil.parseClaims(token);
        assertThat(claims.getSubject()).isEqualTo(EMAIL); // stored lower-case
        assertThat(claims.getIssuer()).isEqualTo("placemate");
        assertThat(claims.getId()).isNotBlank();
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(claims.get("role", String.class)).isEqualTo("STUDENT");
    }

    @Test
    void passwordOrHashIsNeverPartOfThePayload() {
        String token = jwtUtil.generateToken(1L, EMAIL, UserRole.ADMIN);
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        assertThat(payload).doesNotContainIgnoringCase("password").doesNotContain("$2a$");
    }

    @Test
    void everyTokenGetsAUniqueId() {
        String first = jwtUtil.generateToken(1L, EMAIL, UserRole.STUDENT);
        String second = jwtUtil.generateToken(1L, EMAIL, UserRole.STUDENT);
        assertThat(jwtUtil.parseClaims(first).getId()).isNotEqualTo(jwtUtil.parseClaims(second).getId());
    }

    @Test
    void tokenLifetimeMatchesConfiguration() {
        String token = jwtUtil.generateToken(1L, EMAIL, UserRole.STUDENT);
        Instant expected = Instant.now().plus(Duration.ofMinutes(60));
        assertThat(jwtUtil.extractExpiration(token)).isBetween(expected.minusSeconds(10), expected.plusSeconds(10));
        assertThat(jwtUtil.getTokenLifetimeSeconds()).isEqualTo(3600);
    }

    // ------------------------------------------------------------------ validation and extraction

    @Test
    void validTokenIsAcceptedAndValuesAreExtracted() {
        String token = jwtUtil.generateToken(42L, EMAIL, UserRole.RECRUITER);

        assertThat(jwtUtil.isTokenValid(token)).isTrue();
        assertThat(jwtUtil.isTokenValid(token, EMAIL)).isTrue();
        assertThat(jwtUtil.isTokenValid(token, "STUDENT1@placemate.TEST")).isTrue();
        assertThat(jwtUtil.extractUsername(token)).isEqualTo(EMAIL);
        assertThat(jwtUtil.extractUserId(token)).isEqualTo(42L);
        assertThat(jwtUtil.extractRole(token)).isEqualTo(UserRole.RECRUITER);
    }

    @Test
    void tokenForADifferentUserIsRejectedByTheSubjectCheck() {
        String token = jwtUtil.generateToken(1L, EMAIL, UserRole.STUDENT);
        assertThat(jwtUtil.isTokenValid(token, "someone.else@placemate.test")).isFalse();
        assertThat(jwtUtil.isTokenValid(token, null)).isFalse();
    }

    // ------------------------------------------------------------------ expiry

    @Test
    void expiredTokenIsRejectedWithExpiredJwtException() {
        Clock twoHoursAgo = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
        String oldToken = new JwtUtil(new JwtProperties(SECRET, 60), twoHoursAgo)
                .generateToken(1L, EMAIL, UserRole.STUDENT); // expired one hour ago

        assertThatThrownBy(() -> jwtUtil.parseClaims(oldToken)).isInstanceOf(ExpiredJwtException.class);
        assertThat(jwtUtil.isTokenValid(oldToken)).isFalse();
        assertThat(jwtUtil.isTokenValid(oldToken, EMAIL)).isFalse();
    }

    @Test
    void tokenIsValidJustBeforeAndInvalidJustAfterExpiry() {
        Instant issuedAt = Instant.parse("2026-01-01T10:00:00Z");
        String token = new JwtUtil(new JwtProperties(SECRET, 60), Clock.fixed(issuedAt, ZoneOffset.UTC))
                .generateToken(1L, EMAIL, UserRole.STUDENT);

        JwtUtil at59Minutes = new JwtUtil(new JwtProperties(SECRET, 60),
                Clock.fixed(issuedAt.plus(Duration.ofMinutes(59)), ZoneOffset.UTC));
        JwtUtil at61Minutes = new JwtUtil(new JwtProperties(SECRET, 60),
                Clock.fixed(issuedAt.plus(Duration.ofMinutes(61)), ZoneOffset.UTC));

        assertThat(at59Minutes.isTokenValid(token)).isTrue();
        assertThat(at61Minutes.isTokenValid(token)).isFalse();
        assertThatThrownBy(() -> at61Minutes.parseClaims(token)).isInstanceOf(ExpiredJwtException.class);
    }

    // ------------------------------------------------------------------ forgery attempts

    @Test
    void tamperedPayloadIsRejectedBecauseTheSignatureNoLongerMatches() {
        String token = jwtUtil.generateToken(1L, EMAIL, UserRole.STUDENT);
        String[] parts = token.split("\\.");
        String json = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String forgedJson = json.replace("\"role\":\"STUDENT\"", "\"role\":\"ADMIN\"");
        assertThat(forgedJson).isNotEqualTo(json); // make sure the forgery really changed something
        String forgedToken = parts[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(forgedJson.getBytes(StandardCharsets.UTF_8))
                + "." + parts[2];

        assertThatThrownBy(() -> jwtUtil.parseClaims(forgedToken)).isInstanceOf(SignatureException.class);
        assertThat(jwtUtil.isTokenValid(forgedToken)).isFalse();
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        String foreign = new JwtUtil(new JwtProperties(OTHER_SECRET, 60)).generateToken(1L, EMAIL, UserRole.ADMIN);

        assertThatThrownBy(() -> jwtUtil.parseClaims(foreign)).isInstanceOf(SignatureException.class);
        assertThat(jwtUtil.isTokenValid(foreign)).isFalse();
    }

    @Test
    void unsignedTokenWithAlgNoneIsRejected() {
        String unsigned = Jwts.builder().issuer("placemate").subject(EMAIL).claim("role", "ADMIN")
                .expiration(inOneHour()).compact(); // no signWith(...) -> "alg":"none"

        assertThatThrownBy(() -> jwtUtil.parseClaims(unsigned)).isInstanceOf(JwtException.class);
        assertThat(jwtUtil.isTokenValid(unsigned)).isFalse();
    }

    // ------------------------------------------------------------------ our extra claim rules

    @Test
    void tokenWithWrongIssuerIsRejected() {
        String token = signedToken("someone-else", EMAIL, inOneHour(), "STUDENT");
        assertThat(jwtUtil.isTokenValid(token)).isFalse();
    }

    @Test
    void tokenWithoutSubjectIsRejected() {
        String token = signedToken("placemate", null, inOneHour(), "STUDENT");
        assertThatThrownBy(() -> jwtUtil.parseClaims(token))
                .isInstanceOf(MalformedJwtException.class).hasMessageContaining("subject");
    }

    @Test
    void tokenWithBlankSubjectIsRejected() {
        String token = signedToken("placemate", "  ", inOneHour(), "STUDENT");
        assertThat(jwtUtil.isTokenValid(token)).isFalse();
    }

    @Test
    void tokenWithoutExpirationIsRejectedSoNoTokenLivesForever() {
        String token = signedToken("placemate", EMAIL, null, "STUDENT");
        assertThatThrownBy(() -> jwtUtil.parseClaims(token))
                .isInstanceOf(MalformedJwtException.class).hasMessageContaining("expiration");
    }

    @Test
    void unknownRoleClaimIsRejectedWhenExtracted() {
        String token = signedToken("placemate", EMAIL, inOneHour(), "SUPERUSER");
        assertThatThrownBy(() -> jwtUtil.extractRole(token)).isInstanceOf(MalformedJwtException.class);
    }

    @Test
    void garbageInputIsInvalidAndNeverThrowsFromIsTokenValid() {
        for (String garbage : new String[] {null, "", "   ", "garbage", "a.b.c", "Bearer abc.def.ghi"}) {
            assertThat(jwtUtil.isTokenValid(garbage)).as("input: %s", garbage).isFalse();
        }
        assertThatThrownBy(() -> jwtUtil.parseClaims(null)).isInstanceOf(MalformedJwtException.class);
    }

    // ------------------------------------------------------------------ key strength

    @Test
    void secretShorterThan32BytesIsRejected() {
        assertThatThrownBy(() -> new JwtUtil(new JwtProperties(secret(31, 5), 60)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("at least 32 bytes");
    }

    @Test
    void secretThatIsNotBase64IsRejected() {
        assertThatThrownBy(() -> new JwtUtil(new JwtProperties("this is *** not base64 !!!", 60)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Base64");
    }

    @Test
    void secretOfExactly32BytesIsAccepted() {
        JwtUtil minimal = new JwtUtil(new JwtProperties(secret(32, 3), 60));
        assertThat(minimal.isTokenValid(minimal.generateToken(1L, EMAIL, UserRole.STUDENT))).isTrue();
    }
}
