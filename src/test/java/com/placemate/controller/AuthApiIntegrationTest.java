package com.placemate.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placemate.config.JwtProperties;
import com.placemate.entity.Recruiter;
import com.placemate.entity.Student;
import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import com.placemate.repository.CompanyRepository;
import com.placemate.repository.RecruiterRepository;
import com.placemate.repository.StudentRepository;
import com.placemate.repository.UserRepository;
import com.placemate.security.JwtUtil;
import com.placemate.security.SecurityProbeController;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * End-to-end tests of the account API: real HTTP/JSON through the real security chain, services and database.
 * ENVIRONMENT: H2 (not MySQL). Every test rolls back what it created.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@Import(SecurityProbeController.class)
class AuthApiIntegrationTest {

    private static final String PASSWORD = "Str0ng!Pass";
    private static final String GENERIC_LOGIN_ERROR = "Invalid email or password";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired RecruiterRepository recruiterRepository;
    @Autowired CompanyRepository companyRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtUtil jwtUtil;
    @Autowired JwtProperties jwtProperties;

    // ------------------------------------------------------------------ helpers

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String email(String prefix) {
        return unique(prefix) + "@placemate.test";
    }

    private Map<String, Object> studentBody(String email, String rollNo) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", "Aarav Sharma");
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("phone", "9000000011");
        body.put("rollNo", rollNo);
        body.put("branch", "Computer Science");
        body.put("cgpa", 8.45);
        body.put("graduationYear", 2026);
        return body;
    }

    private Map<String, Object> recruiterBody(String email, String company) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", "Meera Nair");
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("phone", "+919100000011");
        body.put("designation", "Talent Lead");
        body.put("companyName", company);
        body.put("companyIndustry", "Software");
        body.put("companyWebsite", "https://example.test");
        body.put("companyLocation", "Bengaluru");
        return body;
    }

    private ResultActions postJson(String url, Object body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions bearerGet(String url, String token) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions approval(long recruiterId, Object body, String token) throws Exception {
        return mockMvc.perform(patch("/api/admin/recruiters/" + recruiterId + "/approval")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    /** Logs in through the API and returns the JWT. */
    private String loginToken(String email, String password) throws Exception {
        String json = postJson("/api/auth/login", Map.of("email", email, "password", password))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).get("token").asText();
    }

    private String registerStudent(String email) throws Exception {
        postJson("/api/auth/register/student", studentBody(email, unique("r"))).andExpect(status().isCreated());
        return loginToken(email, PASSWORD);
    }

    /** Registers a recruiter through the API and returns its recruiter id. */
    private long registerRecruiter(String email, String company) throws Exception {
        postJson("/api/auth/register/recruiter", recruiterBody(email, company)).andExpect(status().isCreated());
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        return recruiterRepository.findByUserId(user.getId()).orElseThrow().getId();
    }

    private String adminToken() {
        User admin = new User();
        admin.setEmail(email("admin"));
        admin.setPasswordHash(passwordEncoder.encode(PASSWORD));
        admin.setRole(UserRole.ADMIN);
        userRepository.saveAndFlush(admin);
        return jwtUtil.generateToken(admin.getId(), admin.getEmail(), UserRole.ADMIN);
    }

    // ------------------------------------------------------------------ student registration

    @Test
    void registersAStudentAndNeverReturnsSecrets() throws Exception {
        String email = email("Stu").toUpperCase().replace("@PLACEMATE.TEST", "@placemate.test"); // mixed case on purpose
        postJson("/api/auth/register/student", studentBody(email, "t-" + UUID.randomUUID().toString().substring(0, 8)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.fullName").value("Aarav Sharma"))
                .andExpect(jsonPath("$.approved").doesNotExist())
                .andExpect(content().string(not(containsStringIgnoringCase("password"))))
                .andExpect(content().string(not(containsStringIgnoringCase("hash"))))
                .andExpect(content().string(not(containsString("$2"))));

        User saved = userRepository.findByEmailIgnoreCase(email.toLowerCase()).orElseThrow();
        assertThat(saved.getEmail()).isEqualTo(email.toLowerCase());
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD);
        assertThat(saved.isEnabled()).isTrue();
        Student student = studentRepository.findByUserId(saved.getId()).orElseThrow();
        assertThat(student.getRollNo()).isEqualTo(student.getRollNo().toUpperCase());
        assertThat(student.getCgpa()).isEqualByComparingTo("8.45");
    }

    @Test
    void anAdminRoleSentInTheBodyIsIgnored() throws Exception {
        String email = email("sneaky");
        Map<String, Object> body = studentBody(email, unique("r"));
        body.put("role", "ADMIN");
        body.put("enabled", false);

        postJson("/api/auth/register/student", body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STUDENT"));

        User saved = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(saved.isEnabled()).isTrue();
    }

    @Test
    void thereIsNoPublicAdminRegistration() throws Exception {
        long before = userRepository.count();

        postJson("/api/auth/register/admin", studentBody(email("evil"), unique("r"))).andExpect(status().isNotFound());

        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    void duplicateEmailIsRejectedWith409EvenInADifferentCase() throws Exception {
        String email = email("dup");
        postJson("/api/auth/register/student", studentBody(email, unique("r"))).andExpect(status().isCreated());

        postJson("/api/auth/register/student", studentBody(email.toUpperCase(), unique("r")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }

    @Test
    void duplicateRollNumberIsRejectedWith409EvenInADifferentCase() throws Exception {
        String roll = "x-" + UUID.randomUUID().toString().substring(0, 8);
        postJson("/api/auth/register/student", studentBody(email("one"), roll)).andExpect(status().isCreated());

        postJson("/api/auth/register/student", studentBody(email("two"), roll.toUpperCase()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Roll number is already registered"));
    }

    @Test
    void invalidInputReturns400WithFieldErrorsAndSavesNothing() throws Exception {
        long before = userRepository.count();
        Map<String, Object> body = studentBody(email("bad"), unique("r"));
        body.put("password", "weakpass");
        body.put("phone", "12");

        postJson("/api/auth/register/student", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("password")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("phone")))
                .andExpect(content().string(not(containsString("weakpass"))));

        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    void passwordContainingTheEmailNameIsRejected() throws Exception {
        Map<String, Object> body = studentBody("jane.doe@placemate.test", unique("r"));
        body.put("password", "My-Jane.Doe-9!x");

        postJson("/api/auth/register/student", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("password")));
    }

    // ------------------------------------------------------------------ recruiter registration

    @Test
    void registersARecruiterAsNotApprovedWithAnUnverifiedCompany() throws Exception {
        String email = email("rec");
        String company = unique("NewCo");

        postJson("/api/auth/register/recruiter", recruiterBody(email, company))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("RECRUITER"))
                .andExpect(jsonPath("$.approved").value(false))
                .andExpect(jsonPath("$.fullName").value("Meera Nair"))
                .andExpect(content().string(not(containsStringIgnoringCase("password"))));

        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        Recruiter recruiter = recruiterRepository.findByUserId(user.getId()).orElseThrow();
        assertThat(recruiter.isApproved()).isFalse();
        assertThat(recruiter.getCompany().getName()).isEqualTo(company);
        assertThat(recruiter.getCompany().isVerified()).isFalse();
    }

    @Test
    void secondRecruiterOfTheSameCompanyIsLinkedNotDuplicated() throws Exception {
        String company = unique("SharedCo");
        long first = registerRecruiter(email("r1"), company);
        long companiesBefore = companyRepository.count();

        long second = registerRecruiter(email("r2"), company.toUpperCase()); // same name, other case

        assertThat(companyRepository.count()).isEqualTo(companiesBefore);
        assertThat(recruiterRepository.findById(second).orElseThrow().getCompany().getId())
                .isEqualTo(recruiterRepository.findById(first).orElseThrow().getCompany().getId());
    }

    @Test
    void duplicateRecruiterEmailIsRejectedWith409() throws Exception {
        String email = email("rdup");
        registerRecruiter(email, unique("Co"));

        postJson("/api/auth/register/recruiter", recruiterBody(email, unique("Co2")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }

    // ------------------------------------------------------------------ login

    @Test
    void loginReturnsATokenThatWorksOnMe() throws Exception {
        String email = email("login");
        registerStudent(email);

        String json = postJson("/api/auth/login", Map.of("email", email.toUpperCase(), "password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(3600))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(content().string(not(containsStringIgnoringCase("hash"))))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(json).get("token").asText();

        bearerGet("/api/auth/me", token).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveIdenticalAnswers() throws Exception {
        String email = email("who");
        registerStudent(email);

        postJson("/api/auth/login", Map.of("email", email, "password", "Wr0ng!Password"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value(GENERIC_LOGIN_ERROR));
        postJson("/api/auth/login", Map.of("email", "nobody@placemate.test", "password", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(GENERIC_LOGIN_ERROR));
    }

    @Test
    void aDisabledAccountIsRevealedOnlyToSomeoneWhoKnowsThePassword() throws Exception {
        String email = email("off");
        registerStudent(email);
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        user.setEnabled(false);
        userRepository.saveAndFlush(user);

        postJson("/api/auth/login", Map.of("email", email, "password", "Wr0ng!Password"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(GENERIC_LOGIN_ERROR));          // nothing leaked
        postJson("/api/auth/login", Map.of("email", email, "password", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Account is disabled"));        // password was right
    }

    @Test
    void aPasswordOver72BytesCannotLogIn() throws Exception {
        String email = email("long");
        registerStudent(email);

        postJson("/api/auth/login", Map.of("email", email, "password", PASSWORD + "x".repeat(80)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(GENERIC_LOGIN_ERROR));
    }

    @Test
    void loginValidationAndMalformedBodiesReturn400() throws Exception {
        postJson("/api/auth/login", Map.of("email", "", "password", "")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed or unreadable request body"));
    }

    @Test
    void anUnapprovedRecruiterCanLogInAndSeesTheFlag() throws Exception {
        String email = email("pend");
        registerRecruiter(email, unique("Co"));

        postJson("/api/auth/login", Map.of("email", email, "password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("RECRUITER"))
                .andExpect(jsonPath("$.user.approved").value(false));
    }

    // ------------------------------------------------------------------ /api/auth/me

    @Test
    void meReturnsTheCurrentProfileForEachRole() throws Exception {
        String studentEmail = email("me-s");
        String studentToken = registerStudent(studentEmail);
        bearerGet("/api/auth/me", studentToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT")).andExpect(jsonPath("$.fullName").value("Aarav Sharma"));

        String recruiterEmail = email("me-r");
        registerRecruiter(recruiterEmail, unique("Co"));
        bearerGet("/api/auth/me", loginToken(recruiterEmail, PASSWORD)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("RECRUITER")).andExpect(jsonPath("$.approved").value(false));

        bearerGet("/api/auth/me", adminToken()).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN")).andExpect(jsonPath("$.fullName").doesNotExist());
    }

    @Test
    void meRejectsMissingGarbageExpiredAndDisabledUserTokens() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required"));
        bearerGet("/api/auth/me", "garbage.token.value").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid authentication token"));

        String email = email("exp");
        String token = registerStudent(email);
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        String expired = Jwts.builder().issuer("placemate").subject(email).claim("uid", user.getId()).claim("role", "STUDENT")
                .issuedAt(Date.from(Instant.now().minus(Duration.ofHours(3))))
                .expiration(Date.from(Instant.now().minus(Duration.ofHours(2))))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.secret())), Jwts.SIG.HS256).compact();
        bearerGet("/api/auth/me", expired).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Token has expired. Please log in again"));

        user.setEnabled(false);
        userRepository.saveAndFlush(user);
        bearerGet("/api/auth/me", token).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Account is disabled"));
    }

    // ------------------------------------------------------------------ change password

    private ResultActions changePassword(String token, String current, String next) throws Exception {
        return mockMvc.perform(put("/api/auth/change-password").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("currentPassword", current, "newPassword", next))));
    }

    @Test
    void changePasswordRequiresALogin() throws Exception {
        mockMvc.perform(put("/api/auth/change-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"a\",\"newPassword\":\"b\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changePasswordRefusesAWrongCurrentPasswordAWeakNewOneAndTheSameOne() throws Exception {
        String email = email("pw");
        String token = registerStudent(email);

        changePassword(token, "Wr0ng!Password", "N3w!Passw0rd").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));
        changePassword(token, PASSWORD, "weak").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("newPassword")));
        changePassword(token, PASSWORD, PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("different")));

        // nothing changed: the original password still works
        loginToken(email, PASSWORD);
    }

    @Test
    void changePasswordSucceedsAndTheOldPasswordStopsWorking() throws Exception {
        String email = email("pw2");
        String token = registerStudent(email);

        changePassword(token, PASSWORD, "N3w!Passw0rd").andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password changed successfully"));

        postJson("/api/auth/login", Map.of("email", email, "password", PASSWORD))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value(GENERIC_LOGIN_ERROR));
        loginToken(email, "N3w!Passw0rd");
        assertThat(userRepository.findByEmailIgnoreCase(email).orElseThrow().getPasswordHash()).startsWith("$2");
    }

    // ------------------------------------------------------------------ recruiter approval

    @Test
    void adminListsPendingRecruitersWithoutSecrets() throws Exception {
        String email = email("pending");
        registerRecruiter(email, unique("PendingCo"));

        mockMvc.perform(get("/api/admin/recruiters/pending").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email=='" + email + "')].approved").value(false))
                .andExpect(jsonPath("$[?(@.email=='" + email + "')].companyName").isNotEmpty())
                .andExpect(content().string(not(containsStringIgnoringCase("hash"))))
                .andExpect(content().string(not(containsString("$2"))));
    }

    @Test
    void onlyAdminsMayUseTheApprovalEndpoints() throws Exception {
        long recruiterId = registerRecruiter(email("guarded"), unique("Co"));
        String studentToken = registerStudent(email("nosy"));
        String recruiterEmail = email("selfish");
        registerRecruiter(recruiterEmail, unique("Co"));
        String recruiterToken = loginToken(recruiterEmail, PASSWORD);

        mockMvc.perform(get("/api/admin/recruiters/pending")).andExpect(status().isUnauthorized());
        bearerGet("/api/admin/recruiters/pending", studentToken).andExpect(status().isForbidden());
        bearerGet("/api/admin/recruiters/pending", recruiterToken).andExpect(status().isForbidden());
        approval(recruiterId, Map.of("approved", true), studentToken).andExpect(status().isForbidden());
        approval(recruiterId, Map.of("approved", true), recruiterToken).andExpect(status().isForbidden()); // cannot approve itself
        assertThat(recruiterRepository.findById(recruiterId).orElseThrow().isApproved()).isFalse();
    }

    @Test
    void adminApprovesARecruiter() throws Exception {
        String email = email("approve");
        long id = registerRecruiter(email, unique("Co"));
        String admin = adminToken();

        approval(id, Map.of("approved", true), admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.approved").value(true))
                .andExpect(jsonPath("$.accountEnabled").value(true))
                .andExpect(jsonPath("$.email").value(email));

        assertThat(recruiterRepository.findById(id).orElseThrow().isApproved()).isTrue();
        mockMvc.perform(get("/api/admin/recruiters/pending").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(jsonPath("$[?(@.email=='" + email + "')]").isEmpty());
        bearerGet("/api/auth/me", loginToken(email, PASSWORD)).andExpect(jsonPath("$.approved").value(true));
    }

    @Test
    void adminRejectsARecruiterWhoCanThenNoLongerLogIn() throws Exception {
        String email = email("reject");
        long id = registerRecruiter(email, unique("Co"));
        String oldToken = loginToken(email, PASSWORD);
        String admin = adminToken();

        approval(id, Map.of("approved", false), admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approved").value(false))
                .andExpect(jsonPath("$.accountEnabled").value(false));

        mockMvc.perform(get("/api/admin/recruiters/pending").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(jsonPath("$[?(@.email=='" + email + "')]").isEmpty());          // a decision was made
        postJson("/api/auth/login", Map.of("email", email, "password", PASSWORD))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Account is disabled"));
        bearerGet("/api/auth/me", oldToken).andExpect(status().isUnauthorized());           // old token dies at once

        approval(id, Map.of("approved", true), admin).andExpect(status().isOk());           // the decision can be reversed
        loginToken(email, PASSWORD);
    }

    @Test
    void approvalWithUnknownIdOrBadBodyIsRejected() throws Exception {
        String admin = adminToken();
        long id = registerRecruiter(email("bodies"), unique("Co"));

        approval(999_999L, Map.of("approved", true), admin).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Recruiter not found"));
        approval(id, Map.of(), admin).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("approved")));
        approval(id, Map.of("approved", "maybe"), admin).andExpect(status().isBadRequest());
        assertThat(recruiterRepository.findById(id).orElseThrow().isApproved()).isFalse();
    }

    // ------------------------------------------------------------------ unapproved recruiters vs protected operations

    @Test
    void anUnapprovedRecruiterCannotUseApprovedOnlyOperationsUntilAnAdminApproves() throws Exception {
        String email = email("jobs");
        long id = registerRecruiter(email, unique("Co"));
        String token = loginToken(email, PASSWORD);

        bearerGet("/api/recruiter/jobs-probe", token).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to access this resource"));

        approval(id, Map.of("approved", true), adminToken()).andExpect(status().isOk());
        bearerGet("/api/recruiter/jobs-probe", token).andExpect(status().isOk());           // the SAME token now works

        // approval withdrawn while the account stays enabled: the guard asks the database every time
        Recruiter recruiter = recruiterRepository.findById(id).orElseThrow();
        recruiter.setApproved(false);
        recruiterRepository.saveAndFlush(recruiter);
        bearerGet("/api/recruiter/jobs-probe", token).andExpect(status().isForbidden());
    }

    @Test
    void studentsAndAnonymousCallersCannotUseApprovedRecruiterOperations() throws Exception {
        mockMvc.perform(get("/api/recruiter/jobs-probe")).andExpect(status().isUnauthorized());
        bearerGet("/api/recruiter/jobs-probe", registerStudent(email("s-jobs"))).andExpect(status().isForbidden());
        bearerGet("/api/recruiter/jobs-probe", adminToken()).andExpect(status().isForbidden());
    }
}
