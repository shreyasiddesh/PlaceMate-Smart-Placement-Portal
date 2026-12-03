package com.placemate.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placemate.entity.MockInterview;
import com.placemate.entity.User;
import com.placemate.entity.enums.InterviewStatus;
import com.placemate.entity.enums.UserRole;
import com.placemate.repository.EvaluationRepository;
import com.placemate.repository.MockInterviewRepository;
import com.placemate.repository.RecruiterRepository;
import com.placemate.repository.UserRepository;
import com.placemate.security.JwtUtil;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * The demo flows end to end through real HTTP/JSON: jobs, applications and mock interviews.
 * ENVIRONMENT: H2 (not MySQL). Each test rolls back what it created.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class MvpFlowIntegrationTest {

    private static final String PASSWORD = "Str0ng!Pass";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired RecruiterRepository recruiterRepository;
    @Autowired MockInterviewRepository interviewRepository;
    @Autowired EvaluationRepository evaluationRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtUtil jwtUtil;

    // ------------------------------------------------------------------ helpers

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, Object body,
            String token) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private String login(String email) throws Exception {
        return json(send(post("/api/auth/login"), Map.of("email", email, "password", PASSWORD), null)
                .andExpect(status().isOk())).get("token").asText();
    }

    /** Registers a student through the API; returns the JWT. */
    private String student(String branch, double cgpa) throws Exception {
        String email = unique("stu") + "@placemate.test";
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", "Test Student");
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("phone", "9000000021");
        body.put("rollNo", unique("R"));
        body.put("branch", branch);
        body.put("cgpa", cgpa);
        body.put("graduationYear", 2026);
        send(post("/api/auth/register/student"), body, null).andExpect(status().isCreated());
        return login(email);
    }

    private String student() throws Exception {
        return student("Computer Science", 8.5);
    }

    /** Registers a recruiter; returns {token, recruiterId}. The recruiter is NOT approved yet. */
    private Object[] recruiter(String company) throws Exception {
        String email = unique("rec") + "@placemate.test";
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", "Test Recruiter");
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("phone", "9100000021");
        body.put("companyName", company);
        send(post("/api/auth/register/recruiter"), body, null).andExpect(status().isCreated());
        long id = recruiterRepository.findByUserId(userRepository.findByEmailIgnoreCase(email).orElseThrow().getId()).orElseThrow().getId();
        return new Object[] {login(email), id};
    }

    private String admin() {
        User admin = new User();
        admin.setEmail(unique("adm") + "@placemate.test");
        admin.setPasswordHash(passwordEncoder.encode(PASSWORD));
        admin.setRole(UserRole.ADMIN);
        userRepository.saveAndFlush(admin);
        return jwtUtil.generateToken(admin.getId(), admin.getEmail(), UserRole.ADMIN);
    }

    private void approve(Object[] recruiter, String adminToken) throws Exception {
        send(patch("/api/admin/recruiters/" + recruiter[1] + "/approval"), Map.of("approved", true), adminToken).andExpect(status().isOk());
    }

    private Map<String, Object> jobBody(String title) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("description", "Build and maintain Spring Boot services.");
        body.put("location", "Bengaluru");
        body.put("jobType", "FULL_TIME");
        body.put("salaryMin", 500000);
        body.put("salaryMax", 800000);
        body.put("minCgpa", 7.0);
        body.put("eligibleBranches", "Computer Science,Information Technology");
        body.put("deadline", LocalDate.now().plusDays(30).toString());
        return body;
    }

    /** An approved recruiter creates a job; returns {recruiterToken, jobId}. */
    private Object[] approvedRecruiterWithJob(String title) throws Exception {
        Object[] recruiter = recruiter(unique("Co"));
        approve(recruiter, admin());
        long jobId = json(send(post("/api/recruiter/jobs"), jobBody(title), (String) recruiter[0]).andExpect(status().isCreated())).get("id").asLong();
        return new Object[] {recruiter[0], jobId};
    }

    // ------------------------------------------------------------------ jobs

    @Test
    void demoFlowRecruiterIsApprovedCreatesAJobAndStudentsSeeIt() throws Exception {
        Object[] recruiter = recruiter(unique("TechCo"));
        String recruiterToken = (String) recruiter[0];

        // unapproved recruiter: blocked
        send(post("/api/recruiter/jobs"), jobBody("Blocked"), recruiterToken).andExpect(status().isForbidden());

        approve(recruiter, admin());
        send(post("/api/recruiter/jobs"), jobBody("Java Developer"), recruiterToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Java Developer"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.companyName").isNotEmpty());

        String studentToken = student();
        send(get("/api/jobs?q=java developer"), null, studentToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", hasItem("Java Developer")))
                .andExpect(jsonPath("$.totalElements", greaterThan(0)));
        send(get("/api/recruiter/jobs"), null, recruiterToken)
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[*].title", hasItem("Java Developer")));
    }

    @Test
    void recruitersCanOnlyEditTheirOwnJobsAndStudentsCannotManageJobs() throws Exception {
        Object[] owner = approvedRecruiterWithJob("Owner Job");
        Object[] other = recruiter(unique("OtherCo"));
        approve(other, admin());
        String ownerToken = (String) owner[0];
        long jobId = (Long) owner[1];

        Map<String, Object> edited = jobBody("Owner Job (edited)");
        send(put("/api/recruiter/jobs/" + jobId), edited, ownerToken)
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Owner Job (edited)"));
        send(put("/api/recruiter/jobs/" + jobId), edited, (String) other[0]).andExpect(status().isNotFound());
        send(post("/api/recruiter/jobs"), jobBody("Nope"), student()).andExpect(status().isForbidden());
        send(post("/api/recruiter/jobs"), jobBody("Nope"), null).andExpect(status().isUnauthorized());
    }

    @Test
    void jobValidationAndAdminCreation() throws Exception {
        Object[] recruiter = recruiter(unique("Co"));
        approve(recruiter, admin());
        String token = (String) recruiter[0];

        Map<String, Object> past = jobBody("Past");
        past.put("deadline", LocalDate.now().minusDays(1).toString());
        send(post("/api/recruiter/jobs"), past, token).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("deadline")));
        Map<String, Object> badSalary = jobBody("Salary");
        badSalary.put("salaryMin", 900000);
        badSalary.put("salaryMax", 100000);
        send(post("/api/recruiter/jobs"), badSalary, token).andExpect(status().isBadRequest());
        send(post("/api/recruiter/jobs"), Map.of("title", ""), token).andExpect(status().isBadRequest());

        // admin: must name a company
        String admin = admin();
        send(post("/api/admin/jobs"), jobBody("Admin Job"), admin).andExpect(status().isBadRequest());
        Long companyId = recruiterRepository.findById((Long) recruiter[1]).orElseThrow().getCompany().getId();
        Map<String, Object> adminJob = jobBody("Admin Job");
        adminJob.put("companyId", companyId);
        send(post("/api/admin/jobs"), adminJob, admin).andExpect(status().isCreated());
        send(get("/api/admin/jobs"), null, admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", hasItem("Admin Job")));
        send(get("/api/admin/jobs"), null, token).andExpect(status().isForbidden());
    }

    @Test
    void closedJobsAreHiddenFromStudentsAndCannotBeAppliedTo() throws Exception {
        Object[] owner = approvedRecruiterWithJob("Soon Closed");
        long jobId = (Long) owner[1];
        Map<String, Object> closed = jobBody("Soon Closed");
        closed.put("status", "CLOSED");
        send(put("/api/recruiter/jobs/" + jobId), closed, (String) owner[0]).andExpect(status().isOk());

        String studentToken = student();
        send(get("/api/jobs/" + jobId), null, studentToken).andExpect(status().isNotFound());
        send(get("/api/jobs"), null, studentToken).andExpect(jsonPath("$.content[*].id", not(hasItem((int) jobId))));
        send(post("/api/student/applications"), Map.of("jobId", jobId), studentToken)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("This job is closed"));
        send(get("/api/jobs/" + jobId), null, (String) owner[0]).andExpect(status().isOk()); // staff still see it
    }

    // ------------------------------------------------------------------ applications

    @Test
    void demoFlowStudentAppliesAndTracksTheStatus() throws Exception {
        Object[] owner = approvedRecruiterWithJob("Backend Engineer");
        String recruiterToken = (String) owner[0];
        long jobId = (Long) owner[1];
        String studentToken = student();

        send(get("/api/jobs/" + jobId), null, studentToken).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Backend Engineer"));
        long applicationId = json(send(post("/api/student/applications"), Map.of("jobId", jobId), studentToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.jobTitle").value("Backend Engineer"))).get("id").asLong();

        // duplicate application
        send(post("/api/student/applications"), Map.of("jobId", jobId), studentToken)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("You have already applied for this job"));

        send(get("/api/student/applications"), null, studentToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("APPLIED"))
                .andExpect(jsonPath("$.content[0].jobTitle").value("Backend Engineer"));

        // recruiter reviews
        send(get("/api/recruiter/jobs/" + jobId + "/applications"), null, recruiterToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].studentName").value("Test Student"))
                .andExpect(jsonPath("$.content[0].studentCgpa").value(8.5))
                .andExpect(content().string(not(containsString("password"))));
        send(patch("/api/recruiter/applications/" + applicationId + "/status"),
                Map.of("status", "SHORTLISTED", "remarks", "Great profile"), recruiterToken)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SHORTLISTED"));

        // student sees the new status and remarks
        send(get("/api/student/applications"), null, studentToken)
                .andExpect(jsonPath("$.content[0].status").value("SHORTLISTED"))
                .andExpect(jsonPath("$.content[0].remarks").value("Great profile"));
    }

    @Test
    void applicationEligibilityRulesAreEnforced() throws Exception {
        Object[] owner = approvedRecruiterWithJob("Strict Job"); // min CGPA 7.0, CS/IT only

        send(post("/api/student/applications"), Map.of("jobId", owner[1]), student("Computer Science", 6.5))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("CGPA")));
        send(post("/api/student/applications"), Map.of("jobId", owner[1]), student("Mechanical", 9.0))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("branch")));
        send(post("/api/student/applications"), Map.of("jobId", 999_999), student()).andExpect(status().isNotFound());
        send(post("/api/student/applications"), Map.of(), student()).andExpect(status().isBadRequest());
        send(post("/api/student/applications"), Map.of("jobId", owner[1]), (String) owner[0]).andExpect(status().isForbidden());
    }

    @Test
    void recruitersOnlySeeAndChangeApplicationsOfTheirOwnJobs() throws Exception {
        Object[] owner = approvedRecruiterWithJob("Mine");
        Object[] other = recruiter(unique("OtherCo"));
        approve(other, admin());
        String studentToken = student();
        long applicationId = json(send(post("/api/student/applications"), Map.of("jobId", owner[1]), studentToken)
                .andExpect(status().isCreated())).get("id").asLong();

        send(get("/api/recruiter/jobs/" + owner[1] + "/applications"), null, (String) other[0]).andExpect(status().isNotFound());
        send(patch("/api/recruiter/applications/" + applicationId + "/status"), Map.of("status", "REJECTED"), (String) other[0])
                .andExpect(status().isNotFound());
        send(patch("/api/recruiter/applications/" + applicationId + "/status"), Map.of("status", "WITHDRAWN"), (String) owner[0])
                .andExpect(status().isBadRequest());
        send(patch("/api/recruiter/applications/" + applicationId + "/status"), Map.of("status", "APPLIED"), (String) owner[0])
                .andExpect(status().isBadRequest());

        // admin overview + update
        String admin = admin();
        send(get("/api/admin/applications?jobId=" + owner[1]), null, admin)
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(applicationId));
        send(patch("/api/admin/applications/" + applicationId + "/status"), Map.of("status", "SELECTED"), admin)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SELECTED"));
        send(get("/api/student/applications"), null, studentToken).andExpect(jsonPath("$.content[0].status").value("SELECTED"));
    }

    // ------------------------------------------------------------------ mock interviews

    private JsonNode startInterview(String token, String category, int count) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        if (category != null) {
            body.put("category", category);
        }
        body.put("count", count);
        return json(send(post("/api/student/interviews"), body, token).andExpect(status().isCreated()));
    }

    @Test
    void demoFlowStudentCompletesAMockInterviewAndSeesSavedResults() throws Exception {
        String token = student();
        JsonNode started = startInterview(token, "DBMS", 3);
        long interviewId = started.get("id").asLong();

        assertThat(started.get("status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(started.get("questions")).hasSize(3);
        assertThat(started.get("remainingSeconds").asLong()).isPositive();
        String startedJson = started.toString();
        assertThat(startedJson).doesNotContain("modelAnswer").doesNotContain("expectedKeywords").doesNotContain("keywordScore");

        // answer the first question well (keywords of ACID-style answers), leave the others blank
        List<Map<String, Object>> answers = new ArrayList<>();
        JsonNode first = started.get("questions").get(0);
        answers.add(Map.of("questionId", first.get("questionId").asLong(),
                "answerText", "A primary key uniquely identifies each row and cannot be null. A foreign key references another "
                        + "table to enforce referential integrity. Atomicity, consistency, isolation and durability keep a transaction safe; "
                        + "normalization removes redundancy and anomaly through 1NF, 2NF and 3NF dependency rules.",
                "timeTakenSec", 60));

        JsonNode result = json(send(post("/api/student/interviews/" + interviewId + "/submit"), Map.of("answers", answers), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.overallScore").isNumber())
                .andExpect(jsonPath("$.overallFeedback").isNotEmpty())
                .andExpect(jsonPath("$.questions[0].feedback").isNotEmpty())
                .andExpect(jsonPath("$.questions[0].modelAnswer").isNotEmpty()));
        assertThat(result.get("overallScore").asDouble()).isGreaterThan(0).isLessThanOrEqualTo(100);
        // unanswered questions score 0 and are explained
        boolean someBlank = false;
        for (JsonNode q : result.get("questions")) {
            if (q.get("totalScore").asDouble() == 0) {
                someBlank = true;
                assertThat(q.get("feedback").asText()).contains("No answer");
            }
        }
        assertThat(someBlank).isTrue();

        // saved in the database: session, answers and one evaluation per question
        MockInterview saved = interviewRepository.findById(interviewId).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(InterviewStatus.COMPLETED);
        assertThat(saved.getOverallScore()).isNotNull();
        assertThat(saved.getAnswers()).hasSize(3);
        assertThat(evaluationRepository.findByAnswerMockInterviewId(interviewId)).hasSize(3);

        // and it can be read again later, plus it is in the history
        send(get("/api/student/interviews/" + interviewId), null, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallScore").value(result.get("overallScore").asDouble()))
                .andExpect(jsonPath("$.questions", org.hamcrest.Matchers.hasSize(3)));
        send(get("/api/student/interviews"), null, token)
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(interviewId))
                .andExpect(jsonPath("$.content[0].status").value("COMPLETED")).andExpect(jsonPath("$.content[0].questionCount").value(3));
    }

    @Test
    void anInterviewCanOnlyBeSubmittedOnceAndOnlyWithItsOwnQuestions() throws Exception {
        String token = student();
        JsonNode started = startInterview(token, "JAVA", 2);
        long id = started.get("id").asLong();
        long questionId = started.get("questions").get(0).get("questionId").asLong();

        send(post("/api/student/interviews/" + id + "/submit"),
                Map.of("answers", List.of(Map.of("questionId", 999_999, "answerText", "x"))), token).andExpect(status().isBadRequest());
        send(post("/api/student/interviews/" + id + "/submit"),
                Map.of("answers", List.of(Map.of("questionId", questionId, "answerText", "x"), Map.of("questionId", questionId, "answerText", "y"))),
                token).andExpect(status().isBadRequest());
        send(post("/api/student/interviews/" + id + "/submit"), Map.of("answers", List.of()), token).andExpect(status().isBadRequest());

        send(post("/api/student/interviews/" + id + "/submit"),
                Map.of("answers", List.of(Map.of("questionId", questionId, "answerText", "JVM executes bytecode"))), token)
                .andExpect(status().isOk());
        send(post("/api/student/interviews/" + id + "/submit"),
                Map.of("answers", List.of(Map.of("questionId", questionId, "answerText", "again"))), token)
                .andExpect(status().isBadRequest());
    }

    @Test
    void anotherStudentCannotSeeOrSubmitSomeoneElsesInterview() throws Exception {
        JsonNode started = startInterview(student(), "SQL", 2);
        long id = started.get("id").asLong();
        String intruder = student();

        send(get("/api/student/interviews/" + id), null, intruder).andExpect(status().isNotFound());
        send(post("/api/student/interviews/" + id + "/submit"),
                Map.of("answers", List.of(Map.of("questionId", started.get("questions").get(0).get("questionId").asLong(), "answerText", "x"))),
                intruder).andExpect(status().isNotFound());
        send(get("/api/student/interviews"), null, intruder).andExpect(jsonPath("$.totalElements").value(0));
        send(get("/api/student/interviews/" + id), null, (String) approvedRecruiterWithJob("X")[0]).andExpect(status().isForbidden());
    }

    @Test
    void aLateSubmissionIsRefusedAndTheInterviewExpires() throws Exception {
        String token = student();
        JsonNode started = startInterview(token, "OOP", 2);
        long id = started.get("id").asLong();

        MockInterview interview = interviewRepository.findById(id).orElseThrow();
        interview.setStartedAt(LocalDateTime.now().minusHours(2)); // pretend it started two hours ago
        interviewRepository.saveAndFlush(interview);

        send(post("/api/student/interviews/" + id + "/submit"),
                Map.of("answers", List.of(Map.of("questionId", started.get("questions").get(0).get("questionId").asLong(), "answerText", "late"))),
                token).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("The interview time is over"));
        assertThat(interviewRepository.findById(id).orElseThrow().getStatus()).isEqualTo(InterviewStatus.EXPIRED);
    }

    @Test
    void startingWithoutABodyGivesATechnicalMixAndHrIsOnlyUsedOnRequest() throws Exception {
        String token = student();
        JsonNode mix = json(send(post("/api/student/interviews"), null, token).andExpect(status().isCreated()));
        assertThat(mix.get("interviewType").asText()).isEqualTo("TECHNICAL");
        assertThat(mix.get("questions")).hasSize(5);
        mix.get("questions").forEach(q -> assertThat(q.get("category").asText()).isNotEqualTo("HR"));

        JsonNode hr = startInterview(token, "HR", 2);
        assertThat(hr.get("interviewType").asText()).isEqualTo("HR");
        send(post("/api/student/interviews"), Map.of("count", 50), token).andExpect(status().isBadRequest());
    }
}
