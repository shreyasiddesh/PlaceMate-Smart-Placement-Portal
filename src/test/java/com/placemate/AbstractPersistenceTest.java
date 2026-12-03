package com.placemate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.placemate.entity.Application;
import com.placemate.entity.Company;
import com.placemate.entity.Evaluation;
import com.placemate.entity.InterviewAnswer;
import com.placemate.entity.InterviewQuestion;
import com.placemate.entity.Job;
import com.placemate.entity.MockInterview;
import com.placemate.entity.Notification;
import com.placemate.entity.Recruiter;
import com.placemate.entity.Skill;
import com.placemate.entity.Student;
import com.placemate.entity.StudentEducation;
import com.placemate.entity.StudentSkill;
import com.placemate.entity.User;
import com.placemate.entity.enums.ApplicationStatus;
import com.placemate.entity.enums.InterviewType;
import com.placemate.entity.enums.JobStatus;
import com.placemate.entity.enums.JobType;
import com.placemate.entity.enums.NotificationType;
import com.placemate.entity.enums.QuestionCategory;
import com.placemate.entity.enums.QuestionDifficulty;
import com.placemate.entity.enums.UserRole;
import com.placemate.repository.ApplicationRepository;
import com.placemate.repository.CompanyRepository;
import com.placemate.repository.EvaluationRepository;
import com.placemate.repository.InterviewAnswerRepository;
import com.placemate.repository.InterviewQuestionRepository;
import com.placemate.repository.JobRepository;
import com.placemate.repository.MockInterviewRepository;
import com.placemate.repository.NotificationRepository;
import com.placemate.repository.RecruiterRepository;
import com.placemate.repository.SkillRepository;
import com.placemate.repository.StudentRepository;
import com.placemate.repository.StudentSkillRepository;
import com.placemate.repository.UserRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Shared persistence tests. Subclasses decide WHICH database they run against:
 *  - H2PersistenceTest    -> in-memory H2 (isolated, always runs)
 *  - MySqlPersistenceTest -> the real MySQL server (runs only when DB_PASSWORD is set)
 *
 * Each test method runs inside a transaction that is rolled back afterwards, so tests never
 * leave data behind (important when running against the real MySQL database).
 * replace = NONE stops Spring from swapping our configured datasource for an embedded one.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
abstract class AbstractPersistenceTest {

    private static final List<String> EXPECTED_TABLES = List.of(
            "users", "students", "recruiters", "companies", "jobs", "applications", "skills",
            "student_skills", "job_skills", "student_education", "student_projects",
            "interview_questions", "mock_interviews", "interview_answers", "evaluations", "notifications");

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired UserRepository userRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired RecruiterRepository recruiterRepository;
    @Autowired CompanyRepository companyRepository;
    @Autowired JobRepository jobRepository;
    @Autowired ApplicationRepository applicationRepository;
    @Autowired SkillRepository skillRepository;
    @Autowired StudentSkillRepository studentSkillRepository;
    @Autowired InterviewQuestionRepository questionRepository;
    @Autowired MockInterviewRepository mockInterviewRepository;
    @Autowired InterviewAnswerRepository answerRepository;
    @Autowired EvaluationRepository evaluationRepository;
    @Autowired NotificationRepository notificationRepository;

    // ------------------------------------------------------------------ helpers

    /** SQLState defined by the SQL standard for "check constraint violated" (used by H2). */
    private static final String SQL_STATE_CHECK_VIOLATION = "23514";
    /** H2's own SQLState for a violated CHECK constraint. */
    private static final String H2_SQL_STATE_CHECK_VIOLATION = "23513";
    /** MySQL 8.0.16+ vendor code ER_CHECK_CONSTRAINT_VIOLATED (SQLState is the generic HY000). */
    private static final int MYSQL_ERROR_CHECK_VIOLATION = 3819;

    /**
     * Asserts that the action failed because the database rejected a CHECK constraint, and that
     * it was exactly the expected constraint.
     *
     * Why not simply assert DataIntegrityViolationException? Spring translates SQL errors using
     * the SQLState / vendor error code. H2 reports SQLState 23513 (class 23 = integrity
     * violation) so Spring throws DataIntegrityViolationException. MySQL reports the generic
     * SQLState HY000 with vendor code 3819, which Spring's MySQL error-code table does not list,
     * so Spring throws UncategorizedSQLException (JdbcTemplate) or JpaSystemException (JPA).
     * The Spring exception type therefore depends on the database, but the SQLException at the
     * root of the cause chain always carries the real database error, so we assert on that.
     */
    private static void assertCheckConstraintViolated(ThrowingCallable action, String constraintName) {
        Throwable thrown = catchThrowable(action);
        assertThat(thrown).as("the database should have rejected the statement").isNotNull();

        SQLException cause = deepestSqlException(thrown);
        // SQLException implements Iterable<Throwable>, so cast to pick the unambiguous assertThat(Throwable).
        assertThat((Throwable) cause).as("a SQLException should be in the cause chain of %s", thrown).isNotNull();

        boolean isCheckViolation = SQL_STATE_CHECK_VIOLATION.equals(cause.getSQLState())
                || H2_SQL_STATE_CHECK_VIOLATION.equals(cause.getSQLState())
                || cause.getErrorCode() == MYSQL_ERROR_CHECK_VIOLATION;
        assertThat(isCheckViolation)
                .as("expected a CHECK constraint violation but got SQLState=%s, errorCode=%d, message=%s",
                        cause.getSQLState(), cause.getErrorCode(), cause.getMessage())
                .isTrue();
        // Make sure the right constraint fired (names are lower-case in MySQL, may be upper-case in H2).
        assertThat(cause.getMessage().toLowerCase()).contains(constraintName.toLowerCase());
    }

    /** Walks the cause chain and returns the deepest (most specific) SQLException, or null. */
    private static SQLException deepestSqlException(Throwable throwable) {
        SQLException found = null;
        for (Throwable t = throwable; t != null; t = t.getCause()) {
            if (t instanceof SQLException sqlException) {
                found = sqlException;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return found;
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private User newUser(UserRole role) {
        User user = new User();
        user.setEmail(unique("user") + "@placemate.test");
        user.setPasswordHash("!TEST_HASH");
        user.setRole(role);
        return userRepository.saveAndFlush(user);
    }

    private Student newStudent(User user) {
        Student student = new Student();
        student.setUser(user);
        student.setFullName("Test Student");
        student.setRollNo(unique("ROLL"));
        student.setBranch("Computer Science");
        student.setCgpa(new BigDecimal("8.00"));
        student.setGraduationYear(2026);
        return studentRepository.saveAndFlush(student);
    }

    private Company newCompany() {
        Company company = new Company();
        company.setName(unique("Company"));
        return companyRepository.saveAndFlush(company);
    }

    private Job newJob(Company company, User postedBy) {
        Job job = new Job();
        job.setCompany(company);
        job.setPostedBy(postedBy);
        job.setTitle(unique("Job"));
        job.setDescription("Test job");
        job.setJobType(JobType.FULL_TIME);
        return jobRepository.saveAndFlush(job);
    }

    // ------------------------------------------------------------------ schema / Flyway

    @Test
    void flywayAppliedAllMigrationsSuccessfully() {
        Integer applied = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE AND version IS NOT NULL", Integer.class);
        Integer failed = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = FALSE", Integer.class);
        assertThat(applied).isGreaterThanOrEqualTo(2);
        assertThat(failed).isZero();
    }

    @Test
    void allSixteenTablesExist() throws Exception {
        Set<String> found = new HashSet<>();
        try (Connection connection = dataSource.getConnection();
             ResultSet rs = connection.getMetaData().getTables(connection.getCatalog(), null, "%", new String[] {"TABLE"})) {
            while (rs.next()) {
                found.add(rs.getString("TABLE_NAME").toLowerCase());
            }
        }
        assertThat(found).containsAll(EXPECTED_TABLES);
    }

    @Test
    void sampleDataWasSeeded() {
        assertThat(userRepository.count()).isGreaterThanOrEqualTo(6);
        assertThat(companyRepository.count()).isGreaterThanOrEqualTo(3);
        assertThat(studentRepository.count()).isGreaterThanOrEqualTo(3);
        assertThat(recruiterRepository.count()).isGreaterThanOrEqualTo(2);
        assertThat(skillRepository.count()).isGreaterThanOrEqualTo(16);
        assertThat(jobRepository.count()).isGreaterThanOrEqualTo(4);
        assertThat(questionRepository.count()).isGreaterThanOrEqualTo(16);
    }

    @Test
    void sampleAccountsCannotLogInBecauseHashIsNotARealBcryptHash() {
        List<User> sample = userRepository.findAll().stream()
                .filter(u -> u.getEmail().endsWith("@placemate.test") && u.getPasswordHash().startsWith("!SAMPLE"))
                .toList();
        assertThat(sample).hasSizeGreaterThanOrEqualTo(6);
    }

    // ------------------------------------------------------------------ save & retrieve

    @Test
    void savesAndRetrievesUserWithEnumStoredAsText() {
        User saved = newUser(UserRole.RECRUITER);
        em.clear();

        User found = userRepository.findByEmailIgnoreCase(saved.getEmail().toUpperCase()).orElseThrow();
        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getRole()).isEqualTo(UserRole.RECRUITER);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();

        String rawRole = jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, saved.getId());
        assertThat(rawRole).isEqualTo("RECRUITER");
    }

    @Test
    void savesStudentWithEducationAndSkillsThroughCascade() {
        User user = newUser(UserRole.STUDENT);
        Student student = newStudent(user);
        Skill skill = skillRepository.findByNameIgnoreCase("java").orElseThrow();

        StudentEducation education = new StudentEducation();
        education.setStudent(student);
        education.setLevel("B.Tech");
        education.setInstitution("Test Institute");
        student.getEducations().add(education);
        student.getSkills().add(new StudentSkill(student, skill, 5));
        studentRepository.saveAndFlush(student);
        em.clear();

        Student found = studentRepository.findByUserId(user.getId()).orElseThrow();
        assertThat(found.getEducations()).hasSize(1);
        assertThat(found.getSkills()).hasSize(1);
        List<StudentSkill> links = studentSkillRepository.findByStudentId(found.getId());
        assertThat(links).hasSize(1);
        assertThat(links.get(0).getProficiency()).isEqualTo(5);
        assertThat(links.get(0).getSkill().getName()).isEqualTo("Java");
    }

    @Test
    void savesJobAndFindsItByStatusWithPagination() {
        User poster = newUser(UserRole.RECRUITER);
        Job job = newJob(newCompany(), poster);
        em.clear();

        Job found = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(JobStatus.OPEN);
        assertThat(found.getMinCgpa()).isEqualByComparingTo("0");
        assertThat(jobRepository.findByStatus(JobStatus.OPEN, PageRequest.of(0, 2)).getContent()).hasSize(2);
        assertThat(jobRepository.findByPostedById(poster.getId(), PageRequest.of(0, 5)).getTotalElements()).isEqualTo(1);
    }

    @Test
    void recruiterApprovalFlagDefaultsToFalseAndCanBeQueried() {
        User user = newUser(UserRole.RECRUITER);
        Recruiter recruiter = new Recruiter();
        recruiter.setUser(user);
        recruiter.setCompany(newCompany());
        recruiter.setFullName("New Recruiter");
        recruiterRepository.saveAndFlush(recruiter);

        assertThat(recruiterRepository.findByApproved(false)).extracting(Recruiter::getId).contains(recruiter.getId());
        assertThat(recruiterRepository.findByUserId(user.getId())).isPresent();
    }

    @Test
    void savesInterviewSessionAnswerEvaluationAndNotification() {
        User studentUser = newUser(UserRole.STUDENT);
        Student student = newStudent(studentUser);
        InterviewQuestion question = questionRepository
                .findByCategoryAndDifficultyAndActiveTrue(QuestionCategory.JAVA, QuestionDifficulty.EASY).get(0);

        MockInterview interview = new MockInterview();
        interview.setStudent(student);
        interview.setInterviewType(InterviewType.TECHNICAL);
        mockInterviewRepository.saveAndFlush(interview);

        InterviewAnswer answer = new InterviewAnswer();
        answer.setMockInterview(interview);
        answer.setQuestion(question);
        answer.setAnswerText("JVM runs bytecode");
        answerRepository.saveAndFlush(answer);

        Evaluation evaluation = new Evaluation();
        evaluation.setAnswer(answer);
        evaluation.setTotalScore(new BigDecimal("72.50"));
        evaluation.setFeedback("Mention JRE and JDK.");
        evaluationRepository.saveAndFlush(evaluation);

        Notification notification = new Notification();
        notification.setUser(studentUser);
        notification.setType(NotificationType.EVALUATION_READY);
        notification.setMessage("Your interview was evaluated.");
        notificationRepository.saveAndFlush(notification);
        em.clear();

        assertThat(evaluationRepository.findByAnswerMockInterviewId(interview.getId())).hasSize(1);
        assertThat(evaluationRepository.findByAnswerId(answer.getId()).orElseThrow().getTotalScore())
                .isEqualByComparingTo("72.50");
        assertThat(answerRepository.findByMockInterviewId(interview.getId())).hasSize(1);
        assertThat(notificationRepository.countByUserIdAndReadFalse(studentUser.getId())).isEqualTo(1);
        assertThat(notificationRepository.findByUserIdOrderByCreatedAtDesc(studentUser.getId(), PageRequest.of(0, 5))
                .getContent()).hasSize(1);
    }

    // ------------------------------------------------------------------ constraints

    @Test
    void uniqueConstraintRejectsDuplicateEmail() {
        User first = newUser(UserRole.STUDENT);
        User duplicate = new User();
        duplicate.setEmail(first.getEmail());
        duplicate.setPasswordHash("!X");
        duplicate.setRole(UserRole.STUDENT);

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void uniqueConstraintRejectsDuplicateRollNumber() {
        Student existing = newStudent(newUser(UserRole.STUDENT));
        Student clash = new Student();
        clash.setUser(newUser(UserRole.STUDENT));
        clash.setFullName("Clash");
        clash.setRollNo(existing.getRollNo());
        clash.setBranch("IT");
        clash.setCgpa(new BigDecimal("7.0"));
        clash.setGraduationYear(2026);

        assertThatThrownBy(() -> studentRepository.saveAndFlush(clash))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void uniqueConstraintPreventsApplyingToSameJobTwice() {
        Student student = newStudent(newUser(UserRole.STUDENT));
        Job job = newJob(newCompany(), newUser(UserRole.RECRUITER));

        Application first = new Application();
        first.setStudent(student);
        first.setJob(job);
        applicationRepository.saveAndFlush(first);
        assertThat(applicationRepository.existsByStudentIdAndJobId(student.getId(), job.getId())).isTrue();
        assertThat(first.getStatus()).isEqualTo(ApplicationStatus.APPLIED);

        Application second = new Application();
        second.setStudent(student);
        second.setJob(job);
        assertThatThrownBy(() -> applicationRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void oneStudentProfilePerUserIsEnforced() {
        User user = newUser(UserRole.STUDENT);
        newStudent(user);
        Student second = new Student();
        second.setUser(user);
        second.setFullName("Second");
        second.setRollNo(unique("ROLL"));
        second.setBranch("IT");
        second.setCgpa(new BigDecimal("7.0"));
        second.setGraduationYear(2026);

        assertThatThrownBy(() -> studentRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void foreignKeyRejectsStudentPointingToMissingUser() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO students (user_id, full_name, roll_no, branch, cgpa, graduation_year) "
                        + "VALUES (?, 'Ghost', ?, 'CS', 7.0, 2026)", 999_999_999L, unique("ROLL")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void foreignKeyRejectsDeletingAUserThatStillHasAStudentProfile() {
        User user = newUser(UserRole.STUDENT);
        newStudent(user);
        em.flush();

        assertThatThrownBy(() -> jdbc.update("DELETE FROM users WHERE id = ?", user.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void checkConstraintRejectsCgpaAboveTen() {
        Student student = new Student();
        student.setUser(newUser(UserRole.STUDENT));
        student.setFullName("Too Good");
        student.setRollNo(unique("ROLL"));
        student.setBranch("CS");
        student.setCgpa(new BigDecimal("10.50"));
        student.setGraduationYear(2026);

        assertCheckConstraintViolated(() -> studentRepository.saveAndFlush(student), "ck_students_cgpa");
    }

    @Test
    void checkConstraintRejectsUnknownRoleValue() {
        assertCheckConstraintViolated(() -> jdbc.update(
                "INSERT INTO users (email, password_hash, role) VALUES (?, '!X', 'SUPERUSER')", unique("e") + "@placemate.test"),
                "ck_users_role");
    }

    @Test
    void notNullConstraintRejectsUserWithoutEmail() {
        User user = new User();
        user.setPasswordHash("!X");
        user.setRole(UserRole.STUDENT);
        assertThatThrownBy(() -> userRepository.saveAndFlush(user)).isInstanceOf(Exception.class);
    }
}
