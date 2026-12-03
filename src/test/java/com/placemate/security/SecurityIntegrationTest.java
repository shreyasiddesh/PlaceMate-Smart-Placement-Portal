package com.placemate.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placemate.config.JwtProperties;
import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import com.placemate.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * End-to-end tests of the security chain on the REAL application context (H2 profile, NOT MySQL):
 * real filter chain, real JwtAuthFilter, real database lookups, real JwtUtil. Only the endpoints are
 * test probes (SecurityProbeController). Each test rolls back its database changes.
 *
 * It lives in the security package so it can create expired tokens with JwtUtil's package-private
 * constructor that accepts a Clock.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@Import(SecurityProbeController.class)
class SecurityIntegrationTest {

    private static final String PASSWORD = "Str0ng!Pass";
    private static final String STUDENT_URL = "/api/student/probe";
    private static final String RECRUITER_URL = "/api/recruiter/probe";
    private static final String ADMIN_URL = "/api/admin/probe";

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtUtil jwtUtil;
    @Autowired JwtProperties jwtProperties;
    @Autowired AuthenticationManager authenticationManager;

    // ------------------------------------------------------------------ helpers

    private User createUser(UserRole role) {
        User user = new User();
        user.setEmail("sec-" + UUID.randomUUID().toString().substring(0, 8) + "@placemate.test");
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setRole(role);
        return userRepository.saveAndFlush(user);
    }

    private String tokenFor(User user) {
        return jwtUtil.generateToken(user.getId(), user.getEmail(), user.getRole());
    }

    private ResultActions call(String url, String token) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private static ResultActions expectUnauthorized(ResultActions result, String message, String path) throws Exception {
        return result.andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.path").value(path));
    }

    private static ResultActions expectForbidden(ResultActions result, String path) throws Exception {
        return result.andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("You do not have permission to access this resource"))
                .andExpect(jsonPath("$.path").value(path));
    }

    // ------------------------------------------------------------------ public endpoints

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void aBadTokenInTheHeaderDoesNotBlockAPublicEndpoint() throws Exception {
        Clock twoHoursAgo = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
        String expired = new JwtUtil(jwtProperties, twoHoursAgo).generateToken(1L, "x@placemate.test", UserRole.STUDENT);

        call("/api/health", expired).andExpect(status().isOk());
        call("/api/health", "garbage").andExpect(status().isOk());
    }

    @Test
    void loginAndRegistrationPathsAreNotBlockedBySecurity() throws Exception {
        // No controller exists yet (Phase 2D), so the answer is a 404 - the point is it is NOT 401/403.
        for (String path : List.of("/api/auth/login", "/api/auth/register/student", "/api/auth/register/recruiter")) {
            MvcResult result = mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn();
            assertThat(result.getResponse().getStatus()).as(path).isNotIn(401, 403);
        }
    }

    // ------------------------------------------------------------------ unauthenticated

    @Test
    void protectedEndpointsReturn401WhenNoTokenIsSent() throws Exception {
        for (String url : List.of(STUDENT_URL, RECRUITER_URL, ADMIN_URL, "/api/probe/authenticated",
                "/api/probe/admin-method", "/api/auth/me", "/api/anything-else")) {
            expectUnauthorized(mockMvc.perform(get(url)), "Authentication is required", url);
        }
    }

    @Test
    void nonBearerSchemesAreIgnoredSoTheCallerStaysAnonymous() throws Exception {
        expectUnauthorized(mockMvc.perform(get(STUDENT_URL).header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz")),
                "Authentication is required", STUDENT_URL);
    }

    @Test
    void emptyBearerTokenIsRejected() throws Exception {
        expectUnauthorized(mockMvc.perform(get(STUDENT_URL).header(HttpHeaders.AUTHORIZATION, "Bearer ")),
                "Invalid authentication token", STUDENT_URL);
    }

    @Test
    void validTokenOpensAnEndpointThatOnlyNeedsALogin() throws Exception {
        call("/api/probe/authenticated", tokenFor(createUser(UserRole.STUDENT))).andExpect(status().isOk());
    }

    // ------------------------------------------------------------------ role restrictions

    @Test
    void studentCanOnlyUseStudentEndpoints() throws Exception {
        String token = tokenFor(createUser(UserRole.STUDENT));

        call(STUDENT_URL, token).andExpect(status().isOk()).andExpect(jsonPath("$.area").value("student"));
        expectForbidden(call(RECRUITER_URL, token), RECRUITER_URL);
        expectForbidden(call(ADMIN_URL, token), ADMIN_URL);
    }

    @Test
    void recruiterCanOnlyUseRecruiterEndpoints() throws Exception {
        String token = tokenFor(createUser(UserRole.RECRUITER));

        call(RECRUITER_URL, token).andExpect(status().isOk()).andExpect(jsonPath("$.area").value("recruiter"));
        expectForbidden(call(STUDENT_URL, token), STUDENT_URL);
        expectForbidden(call(ADMIN_URL, token), ADMIN_URL);
    }

    @Test
    void adminCanOnlyUseAdminEndpoints() throws Exception {
        String token = tokenFor(createUser(UserRole.ADMIN));

        call(ADMIN_URL, token).andExpect(status().isOk()).andExpect(jsonPath("$.area").value("admin"));
        expectForbidden(call(STUDENT_URL, token), STUDENT_URL);
        expectForbidden(call(RECRUITER_URL, token), RECRUITER_URL);
    }

    @Test
    void methodLevelSecurityWorksIndependentlyOfUrlRules() throws Exception {
        String studentToken = tokenFor(createUser(UserRole.STUDENT));
        String adminToken = tokenFor(createUser(UserRole.ADMIN));

        expectForbidden(call("/api/probe/admin-method", studentToken), "/api/probe/admin-method");
        call("/api/probe/admin-method", adminToken).andExpect(status().isOk());
    }

    // ------------------------------------------------------------------ bad tokens

    @Test
    void expiredTokenIsRejectedWithAnExpiredMessage() throws Exception {
        User user = createUser(UserRole.STUDENT);
        Clock twoHoursAgo = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
        String expired = new JwtUtil(jwtProperties, twoHoursAgo).generateToken(user.getId(), user.getEmail(), user.getRole());

        expectUnauthorized(call(STUDENT_URL, expired), "Token has expired. Please log in again", STUDENT_URL);
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        User user = createUser(UserRole.STUDENT);
        String[] parts = tokenFor(user).split("\\.");
        String json = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String forgedJson = json.replace("\"role\":\"STUDENT\"", "\"role\":\"ADMIN\"");
        assertThat(forgedJson).isNotEqualTo(json);
        String forged = parts[0] + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(forgedJson.getBytes(StandardCharsets.UTF_8)) + "." + parts[2];

        expectUnauthorized(call(ADMIN_URL, forged), "Invalid authentication token", ADMIN_URL);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        User user = createUser(UserRole.ADMIN);
        String otherSecret = Base64.getEncoder().encodeToString(new byte[48]);
        String foreign = new JwtUtil(new JwtProperties(otherSecret, 60))
                .generateToken(user.getId(), user.getEmail(), user.getRole());

        expectUnauthorized(call(ADMIN_URL, foreign), "Invalid authentication token", ADMIN_URL);
    }

    @Test
    void garbageTokenIsRejected() throws Exception {
        expectUnauthorized(call(STUDENT_URL, "not.a.jwt"), "Invalid authentication token", STUDENT_URL);
    }

    @Test
    void tokenOfAnUnknownUserIsRejected() throws Exception {
        String token = jwtUtil.generateToken(999_999L, "ghost@placemate.test", UserRole.ADMIN);
        expectUnauthorized(call(ADMIN_URL, token), "Invalid authentication token", ADMIN_URL);
    }

    @Test
    void tokenOfADeletedUserStopsWorking() throws Exception {
        User user = createUser(UserRole.STUDENT);
        String token = tokenFor(user);
        call(STUDENT_URL, token).andExpect(status().isOk());

        userRepository.delete(user);
        userRepository.flush();

        expectUnauthorized(call(STUDENT_URL, token), "Invalid authentication token", STUDENT_URL);
    }

    @Test
    void tokenWithAMismatchingUserIdIsRejected() throws Exception {
        User victim = createUser(UserRole.STUDENT);
        User other = createUser(UserRole.STUDENT);
        // right email, but the user id inside the token belongs to somebody else
        String token = jwtUtil.generateToken(other.getId(), victim.getEmail(), UserRole.STUDENT);

        expectUnauthorized(call(STUDENT_URL, token), "Invalid authentication token", STUDENT_URL);
    }

    // ------------------------------------------------------------------ database is the source of truth

    @Test
    void disabledUserCannotUseAnOtherwiseValidToken() throws Exception {
        User user = createUser(UserRole.STUDENT);
        String token = tokenFor(user);
        call(STUDENT_URL, token).andExpect(status().isOk());

        user.setEnabled(false);
        userRepository.saveAndFlush(user);
        expectUnauthorized(call(STUDENT_URL, token), "Account is disabled", STUDENT_URL);

        user.setEnabled(true);                       // the very same token works again once re-enabled
        userRepository.saveAndFlush(user);
        call(STUDENT_URL, token).andExpect(status().isOk());
    }

    @Test
    void databaseRoleWinsOverTheRoleClaimInTheToken() throws Exception {
        User student = createUser(UserRole.STUDENT);
        // a validly signed token that CLAIMS ADMIN although the database says STUDENT
        String claimsAdmin = jwtUtil.generateToken(student.getId(), student.getEmail(), UserRole.ADMIN);

        expectForbidden(call(ADMIN_URL, claimsAdmin), ADMIN_URL);
        call(STUDENT_URL, claimsAdmin).andExpect(status().isOk());

        User admin = createUser(UserRole.ADMIN);
        // the opposite: the token claims STUDENT, the database says ADMIN
        String claimsStudent = jwtUtil.generateToken(admin.getId(), admin.getEmail(), UserRole.STUDENT);

        call(ADMIN_URL, claimsStudent).andExpect(status().isOk());
        expectForbidden(call(STUDENT_URL, claimsStudent), STUDENT_URL);
    }

    @Test
    void aRoleChangeInTheDatabaseTakesEffectOnTheNextRequestWithTheSameToken() throws Exception {
        User user = createUser(UserRole.STUDENT);
        String token = tokenFor(user);
        call(STUDENT_URL, token).andExpect(status().isOk());
        expectForbidden(call(ADMIN_URL, token), ADMIN_URL);

        user.setRole(UserRole.ADMIN);
        userRepository.saveAndFlush(user);

        call(ADMIN_URL, token).andExpect(status().isOk());
        expectForbidden(call(STUDENT_URL, token), STUDENT_URL);
    }

    @Test
    void whoAmIReportsTheDatabaseIdentityAndNeverTheHash() throws Exception {
        User user = createUser(UserRole.RECRUITER);

        call("/api/probe/whoami", tokenFor(user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(user.getEmail()))
                .andExpect(jsonPath("$.role").value("RECRUITER"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_RECRUITER"))
                .andExpect(content().string(not(containsString(user.getPasswordHash()))))
                .andExpect(content().string(not(containsStringIgnoringCase("password"))));
    }

    // ------------------------------------------------------------------ stateless

    @Test
    void noSessionAndNoCookieAreCreated() throws Exception {
        MvcResult result = call(STUDENT_URL, tokenFor(createUser(UserRole.STUDENT))).andExpect(status().isOk()).andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    // ------------------------------------------------------------------ CORS

    @Test
    void preflightFromAnAllowedFrontendOriginIsAccepted() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5500")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5500"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsStringIgnoringCase("authorization")))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    @Test
    void preflightFromAnUnknownOriginIsRejected() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void actualRequestsGetCorsHeadersOnlyForAllowedOrigins() throws Exception {
        mockMvc.perform(get("/api/health").header(HttpHeaders.ORIGIN, "http://localhost:8080"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:8080"));
        mockMvc.perform(get("/api/health").header(HttpHeaders.ORIGIN, "http://evil.example"))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ AuthenticationManager (used by login in 2D)

    @Test
    void authenticationManagerChecksEmailAndBcryptPassword() {
        User user = createUser(UserRole.STUDENT);

        Authentication result = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getEmail(), PASSWORD));

        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getPrincipal()).isInstanceOf(AuthenticatedUser.class);
        assertThat(result.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_STUDENT");
        assertThat(user.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD);

        assertThatThrownBy(() -> authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getEmail(), "Wr0ng!Password")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void authenticationManagerHidesWhetherAnEmailExists() {
        assertThatThrownBy(() -> authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken("nobody@placemate.test", PASSWORD)))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void authenticationManagerRefusesDisabledAccounts() {
        User user = createUser(UserRole.STUDENT);
        user.setEnabled(false);
        userRepository.saveAndFlush(user);

        assertThatThrownBy(() -> authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getEmail(), PASSWORD)))
                .isInstanceOf(DisabledException.class);
    }

    @Test
    void sameBcryptPasswordProducesADifferentHashEveryTime() {
        assertThat(passwordEncoder.encode(PASSWORD)).isNotEqualTo(passwordEncoder.encode(PASSWORD));
        assertThat(passwordEncoder.matches(PASSWORD, passwordEncoder.encode(PASSWORD))).isTrue();
    }

    /**
     * Regression test for a real finding: Spring's plain BCryptPasswordEncoder accepts "the correct first 72
     * bytes + anything". The account here is created with a hash from the PLAIN encoder (as an old or
     * imported account might have), and our strict encoder must still refuse the over-long login attempt.
     */
    @Test
    void passwordsBeyondBcryptsByteLimitCannotLogInByTheirTruncatedPrefix() {
        String seventyTwoBytes = "Aa1!" + "x".repeat(68);
        User user = new User();
        user.setEmail("long-" + UUID.randomUUID().toString().substring(0, 8) + "@placemate.test");
        user.setPasswordHash(new BCryptPasswordEncoder().encode(seventyTwoBytes));
        user.setRole(UserRole.STUDENT);
        userRepository.saveAndFlush(user);

        assertThatThrownBy(() -> authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getEmail(), seventyTwoBytes + "EXTRA-BYTES")))
                .isInstanceOf(BadCredentialsException.class);
        assertThat(authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getEmail(), seventyTwoBytes)).isAuthenticated()).isTrue();
    }
}
