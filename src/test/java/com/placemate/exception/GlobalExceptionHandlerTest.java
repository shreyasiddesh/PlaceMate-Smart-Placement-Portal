package com.placemate.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placemate.dto.request.RegisterStudentRequest;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tests GlobalExceptionHandler in isolation: a throw-away "probe" controller (test code only) throws
 * every kind of exception and we check the JSON that comes back. No Spring Boot context, no database.
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new ProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    /** The SecurityContext is thread-local; never let one test's login leak into the next. */
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ------------------------------------------------------------------ helpers

    /** Every error must have the same shape. */
    private static ResultActions assertStandardShape(ResultActions result, int status, String error, String message, String path)
            throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(error))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.path").value(path));
    }

    private static final String VALID_JSON = """
            {"fullName":"Aarav Sharma","email":"aarav@placemate.test","password":"Str0ng!Pass","phone":"9000000001",
             "rollNo":"CS1","branch":"CS","cgpa":8.5,"graduationYear":2026}""";

    // ------------------------------------------------------------------ our exceptions (400 / 401 / 404 / 409)

    @Test
    void duplicateResourceReturns409() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/duplicate")), 409, "Conflict",
                "Email already registered", "/probe/boom/duplicate");
    }

    @Test
    void resourceNotFoundReturns404() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/notfound")), 404, "Not Found",
                "User not found", "/probe/boom/notfound");
    }

    @Test
    void invalidCredentialsReturns401WithTheGenericMessage() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/credentials")), 401, "Unauthorized",
                "Invalid email or password", "/probe/boom/credentials");
    }

    @Test
    void badRequestReturns400() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/badrequest")), 400, "Bad Request",
                "Current password is incorrect", "/probe/boom/badrequest");
    }

    // ------------------------------------------------------------------ database

    @Test
    void dataIntegrityViolationReturns409WithoutLeakingSqlDetails() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/integrity")), 409, "Conflict",
                "The request conflicts with existing data", "/probe/boom/integrity")
                .andExpect(content().string(not(containsString("uk_users_email"))))
                .andExpect(content().string(not(containsString("jdbc:mysql"))))
                .andExpect(content().string(not(containsString("Duplicate entry"))));
    }

    // ------------------------------------------------------------------ JWT

    @Test
    void expiredJwtReturns401WithAFriendlyMessage() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/expired")), 401, "Unauthorized",
                "Token has expired. Please log in again", "/probe/boom/expired")
                .andExpect(content().string(not(containsString("secret-detail"))));
    }

    @Test
    void invalidJwtReturns401WithoutSayingWhy() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/jwt")), 401, "Unauthorized",
                "Invalid authentication token", "/probe/boom/jwt")
                .andExpect(content().string(not(containsString("secret-detail"))));
    }

    // ------------------------------------------------------------------ Spring Security exceptions

    @Test
    void accessDeniedForALoggedInUserReturns403() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("student@placemate.test", null,
                        List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))));

        assertStandardShape(mockMvc.perform(get("/probe/boom/accessdenied")), 403, "Forbidden",
                "You do not have permission to access this resource", "/probe/boom/accessdenied");
    }

    @Test
    void accessDeniedWithNobodyLoggedInReturns401WithBearerChallenge() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

        assertStandardShape(mockMvc.perform(get("/probe/boom/accessdenied")), 401, "Unauthorized",
                "Authentication is required", "/probe/boom/accessdenied")
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void accessDeniedWithAnEmptySecurityContextReturns401() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/accessdenied")), 401, "Unauthorized",
                "Authentication is required", "/probe/boom/accessdenied");
    }

    @Test
    void badCredentialsAndUnknownUserBothReturnTheSameGenericMessage() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/badcredentials")), 401, "Unauthorized",
                "Invalid email or password", "/probe/boom/badcredentials");
        assertStandardShape(mockMvc.perform(get("/probe/boom/usernotfound")), 401, "Unauthorized",
                "Invalid email or password", "/probe/boom/usernotfound")
                .andExpect(content().string(not(containsString("ghost@placemate.test"))));
    }

    @Test
    void disabledAccountReturns401WithoutDetails() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/disabled")), 401, "Unauthorized",
                "Account is disabled or locked", "/probe/boom/disabled");
    }

    // ------------------------------------------------------------------ unexpected (500)

    @Test
    void unexpectedExceptionReturns500WithAnErrorIdAndNoInternalDetails() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/boom/unexpected")), 500, "Internal Server Error",
                "An unexpected error occurred", "/probe/boom/unexpected")
                .andExpect(jsonPath("$.errorId", not(emptyOrNullString())))
                .andExpect(content().string(not(containsString("hunter2"))))
                .andExpect(content().string(not(containsString("com.placemate"))))
                .andExpect(content().string(not(containsString("NullPointerException"))))
                .andExpect(content().string(not(containsString("jdbc:mysql"))))
                .andExpect(content().string(not(containsString("trace"))));
    }

    @Test
    void eachUnexpectedErrorGetsADifferentErrorId() throws Exception {
        String first = mockMvc.perform(get("/probe/boom/unexpected")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String second = mockMvc.perform(get("/probe/boom/unexpected")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(first).isNotEqualTo(second);
    }

    // ------------------------------------------------------------------ validation (400)

    @Test
    void validRequestBodyPasses() throws Exception {
        mockMvc.perform(post("/probe/student").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isOk());
    }

    @Test
    void validationFailureReturns400WithFieldErrorsAndNeverEchoesThePassword() throws Exception {
        String json = """
                {"fullName":"","email":"jane.doe@placemate.test","password":"Jane.Doe#Pass9","phone":"123",
                 "rollNo":"CS1","branch":"CS","cgpa":11,"graduationYear":2026}""";

        assertStandardShape(mockMvc.perform(post("/probe/student").contentType(MediaType.APPLICATION_JSON).content(json)),
                400, "Bad Request", "Validation failed", "/probe/student")
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("fullName")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("phone")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("cgpa")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("password")))
                .andExpect(jsonPath("$.fieldErrors[*].message",
                        hasItem("Password must not contain the name part of your email address")))
                .andExpect(content().string(not(containsString("Jane.Doe#Pass9"))));
    }

    @Test
    void everyBrokenPasswordRuleIsListedSeparately() throws Exception {
        String json = VALID_JSON.replace("Str0ng!Pass", "abc");
        mockMvc.perform(post("/probe/student").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[?(@.field=='password')]").isArray())
                .andExpect(jsonPath("$.fieldErrors[*].message", hasItem("Password must contain at least one digit")))
                .andExpect(jsonPath("$.fieldErrors[*].message", hasItem("Password must be at least 8 characters long")));
    }

    @Test
    void malformedJsonReturns400WithoutParserDetails() throws Exception {
        assertStandardShape(mockMvc.perform(post("/probe/student").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\": ")),
                400, "Bad Request", "Malformed or unreadable request body", "/probe/student")
                .andExpect(content().string(not(containsString("com.fasterxml"))))
                .andExpect(content().string(not(containsString("JsonParseException"))))
                .andExpect(content().string(not(containsString("Unexpected end"))));
    }

    @Test
    void wrongValueTypeInJsonReturns400() throws Exception {
        String json = VALID_JSON.replace("8.5", "\"not-a-number\"");
        assertStandardShape(mockMvc.perform(post("/probe/student").contentType(MediaType.APPLICATION_JSON).content(json)),
                400, "Bad Request", "Malformed or unreadable request body", "/probe/student");
    }

    // ------------------------------------------------------------------ other Spring MVC errors

    @Test
    void pathVariableOfTheWrongTypeReturns400() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/number/abc")), 400, "Bad Request",
                "Invalid request", "/probe/number/abc");
    }

    @Test
    void missingRequestParameterReturns400() throws Exception {
        assertStandardShape(mockMvc.perform(get("/probe/param")), 400, "Bad Request",
                "Invalid request", "/probe/param");
    }

    @Test
    void wrongHttpMethodReturns405WithAllowHeader() throws Exception {
        assertStandardShape(mockMvc.perform(post("/probe/number/1")), 405, "Method Not Allowed",
                "HTTP method not allowed for this endpoint", "/probe/number/1")
                .andExpect(header().string("Allow", containsString("GET")));
    }

    @Test
    void unsupportedContentTypeReturns415() throws Exception {
        assertStandardShape(mockMvc.perform(post("/probe/student").contentType(MediaType.TEXT_PLAIN).content("hello")),
                415, "Unsupported Media Type", "Unsupported media type", "/probe/student");
    }

    // ------------------------------------------------------------------ test-only controller

    @RestController
    @RequestMapping("/probe")
    static class ProbeController {

        @PostMapping("/student")
        String student(@Valid @RequestBody RegisterStudentRequest request) {
            return "ok";
        }

        @GetMapping("/number/{n}")
        int number(@PathVariable int n) {
            return n;
        }

        @GetMapping("/param")
        String param(@RequestParam String q) {
            return q;
        }

        @GetMapping("/boom/{kind}")
        String boom(@PathVariable String kind) {
            switch (kind) {
                case "duplicate" -> throw new DuplicateResourceException("Email already registered");
                case "notfound" -> throw new ResourceNotFoundException("User not found");
                case "credentials" -> throw new InvalidCredentialsException();
                case "badrequest" -> throw new BadRequestException("Current password is incorrect");
                case "integrity" -> throw new DataIntegrityViolationException(
                        "could not execute statement [Duplicate entry 'x@y.test' for key 'users.uk_users_email'] jdbc:mysql://localhost/placemate_db");
                case "expired" -> throw new ExpiredJwtException(Jwts.header().build(), Jwts.claims().build(), "expired secret-detail");
                case "jwt" -> throw new JwtException("signature check failed secret-detail");
                case "accessdenied" -> throw new AccessDeniedException("Access Denied");
                case "badcredentials" -> throw new BadCredentialsException("Bad credentials");
                case "usernotfound" -> throw new UsernameNotFoundException("ghost@placemate.test not found");
                case "disabled" -> throw new DisabledException("User is disabled");
                case "unexpected" -> throw new IllegalStateException(
                        "NullPointerException at com.placemate.service.Secret password=hunter2 jdbc:mysql://localhost/db trace");
                default -> throw new IllegalArgumentException(kind);
            }
        }
    }
}
