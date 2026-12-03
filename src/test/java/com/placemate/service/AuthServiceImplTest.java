package com.placemate.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.placemate.config.JwtProperties;
import com.placemate.dto.request.ChangePasswordRequest;
import com.placemate.dto.request.LoginRequest;
import com.placemate.dto.request.RegisterRecruiterRequest;
import com.placemate.dto.request.RegisterStudentRequest;
import com.placemate.dto.response.AuthResponse;
import com.placemate.dto.response.UserResponse;
import com.placemate.entity.Company;
import com.placemate.entity.Recruiter;
import com.placemate.entity.Student;
import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import com.placemate.exception.BadRequestException;
import com.placemate.exception.DuplicateResourceException;
import com.placemate.exception.InvalidCredentialsException;
import com.placemate.exception.ResourceNotFoundException;
import com.placemate.repository.CompanyRepository;
import com.placemate.repository.RecruiterRepository;
import com.placemate.repository.StudentRepository;
import com.placemate.repository.UserRepository;
import com.placemate.security.JwtUtil;
import com.placemate.security.StrictBcryptPasswordEncoder;
import com.placemate.service.impl.AuthServiceImpl;
import java.math.BigDecimal;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Unit test of AuthServiceImpl: repositories are mocks, the password encoder and JwtUtil are REAL, so hashing
 * and tokens are genuinely exercised. No Spring context and no database.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String PASSWORD = "Str0ng!Pass";

    @Mock UserRepository userRepository;
    @Mock StudentRepository studentRepository;
    @Mock RecruiterRepository recruiterRepository;
    @Mock CompanyRepository companyRepository;
    @Spy PasswordEncoder passwordEncoder = new StrictBcryptPasswordEncoder();

    private final JwtUtil jwtUtil = new JwtUtil(new JwtProperties(Base64.getEncoder().encodeToString(new byte[48]), 60));

    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AuthServiceImpl(userRepository, studentRepository, recruiterRepository, companyRepository,
                passwordEncoder, jwtUtil);
    }

    // ------------------------------------------------------------------ helpers

    private static <T> T withId(T entity, long id) {
        ReflectionTestUtils.setField(entity, "id", id); // ids have no setter on purpose
        return entity;
    }

    private void saveGivesIds() {
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> withId(inv.getArgument(0), 10L));
    }

    private static RegisterStudentRequest studentRequest(String email, String password, String rollNo) {
        return new RegisterStudentRequest("  Aarav Sharma ", email, password, "9000000001", rollNo, " Computer Science ",
                new BigDecimal("8.456"), 2026);
    }

    private static RegisterRecruiterRequest recruiterRequest(String email, String password, String company) {
        return new RegisterRecruiterRequest("Meera Nair", email, password, "9100000001", " ", company,
                "Software", "https://technova.example.test", "Bengaluru", "We build things");
    }

    /**
     * Hashes with a SEPARATE plain encoder, not the @Spy one: this helper is called inside when(...).thenReturn(...),
     * and touching a spy while a stubbing is being set up makes Mockito throw UnfinishedStubbingException.
     */
    private User storedUser(String email, UserRole role, boolean enabled) {
        User user = withId(new User(), 7L);
        user.setEmail(email);
        user.setPasswordHash(new StrictBcryptPasswordEncoder().encode(PASSWORD));
        user.setRole(role);
        user.setEnabled(enabled);
        return user;
    }

    // ------------------------------------------------------------------ student registration

    @Test
    void registersAStudentWithNormalisedFieldsAndAHashedPassword() {
        saveGivesIds();
        when(studentRepository.saveAndFlush(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = service.registerStudent(studentRequest("  Aarav@PlaceMate.TEST ", PASSWORD, " cs/2022-01 "));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertThat(saved.getEmail()).isEqualTo("aarav@placemate.test");           // trimmed + lower-case
        assertThat(saved.getRole()).isEqualTo(UserRole.STUDENT);                    // decided by the endpoint
        assertThat(saved.isEnabled()).isTrue();
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, saved.getPasswordHash())).isTrue();

        ArgumentCaptor<Student> studentCaptor = ArgumentCaptor.forClass(Student.class);
        verify(studentRepository).saveAndFlush(studentCaptor.capture());
        Student student = studentCaptor.getValue();
        assertThat(student.getRollNo()).isEqualTo("CS/2022-01");                    // trimmed + upper-case
        assertThat(student.getFullName()).isEqualTo("Aarav Sharma");
        assertThat(student.getBranch()).isEqualTo("Computer Science");
        assertThat(student.getCgpa()).isEqualByComparingTo("8.46");                 // scaled to 2 decimals
        assertThat(student.getUser()).isSameAs(saved);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.email()).isEqualTo("aarav@placemate.test");
        assertThat(response.role()).isEqualTo(UserRole.STUDENT);
        assertThat(response.fullName()).isEqualTo("Aarav Sharma");
        assertThat(response.approved()).isNull();
    }

    @Test
    void rejectsADuplicateEmailWithoutSavingAnything() {
        when(userRepository.existsByEmailIgnoreCase("taken@placemate.test")).thenReturn(true);

        assertThatThrownBy(() -> service.registerStudent(studentRequest("Taken@placemate.test", PASSWORD, "R1")))
                .isInstanceOf(DuplicateResourceException.class).hasMessage("Email is already registered");
        verify(userRepository, never()).saveAndFlush(any());
        verify(studentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsADuplicateRollNumber() {
        when(studentRepository.existsByRollNo("R1")).thenReturn(true);

        assertThatThrownBy(() -> service.registerStudent(studentRequest("new@placemate.test", PASSWORD, "r1")))
                .isInstanceOf(DuplicateResourceException.class).hasMessage("Roll number is already registered");
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void turnsADatabaseUniqueViolationRaceInto409() {
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("uk_users_email"));

        assertThatThrownBy(() -> service.registerStudent(studentRequest("race@placemate.test", PASSWORD, "R9")))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageNotContaining("uk_users_email");
    }

    @Test
    void doesNotTrustTheWebLayerAndRechecksThePasswordPolicy() {
        assertThatThrownBy(() -> service.registerStudent(studentRequest("a@placemate.test", "weak", "R1")))
                .isInstanceOf(BadRequestException.class);
        String tooManyBytes = "Aa1!" + "é".repeat(35); // 74 bytes
        assertThatThrownBy(() -> service.registerStudent(studentRequest("a@placemate.test", tooManyBytes, "R1")))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("72 bytes");
        assertThatThrownBy(() -> service.registerStudent(studentRequest("aarav.sharma@placemate.test", "My-Aarav.Sharma-9!", "R1")))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("email");
        verify(userRepository, never()).saveAndFlush(any());
    }

    // ------------------------------------------------------------------ recruiter registration

    @Test
    void registersARecruiterAsNotApprovedAndCreatesAnUnverifiedCompany() {
        saveGivesIds();
        when(companyRepository.findByNameIgnoreCase("TechNova Solutions")).thenReturn(Optional.empty());
        when(companyRepository.saveAndFlush(any(Company.class))).thenAnswer(inv -> withId(inv.getArgument(0), 3L));
        when(recruiterRepository.saveAndFlush(any(Recruiter.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = service.registerRecruiter(recruiterRequest("Meera@TechNova.test", PASSWORD, "  TechNova   Solutions "));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        assertThat(userCaptor.getValue().getRole()).isEqualTo(UserRole.RECRUITER);
        assertThat(userCaptor.getValue().getEmail()).isEqualTo("meera@technova.test");

        ArgumentCaptor<Company> companyCaptor = ArgumentCaptor.forClass(Company.class);
        verify(companyRepository).saveAndFlush(companyCaptor.capture());
        assertThat(companyCaptor.getValue().getName()).isEqualTo("TechNova Solutions"); // whitespace collapsed
        assertThat(companyCaptor.getValue().isVerified()).isFalse();

        ArgumentCaptor<Recruiter> recruiterCaptor = ArgumentCaptor.forClass(Recruiter.class);
        verify(recruiterRepository).saveAndFlush(recruiterCaptor.capture());
        assertThat(recruiterCaptor.getValue().isApproved()).isFalse();
        assertThat(recruiterCaptor.getValue().getDesignation()).isNull();           // blank -> null

        assertThat(response.role()).isEqualTo(UserRole.RECRUITER);
        assertThat(response.approved()).isFalse();
    }

    @Test
    void linksToAnExistingCompanyWithoutChangingIt() {
        saveGivesIds();
        Company existing = withId(new Company(), 4L);
        existing.setName("TechNova Solutions");
        existing.setVerified(true);
        existing.setWebsite("https://original.example.test");
        when(companyRepository.findByNameIgnoreCase("technova solutions")).thenReturn(Optional.of(existing));
        when(recruiterRepository.saveAndFlush(any(Recruiter.class))).thenAnswer(inv -> inv.getArgument(0));

        service.registerRecruiter(recruiterRequest("meera@technova.test", PASSWORD, "technova solutions"));

        verify(companyRepository, never()).saveAndFlush(any());
        ArgumentCaptor<Recruiter> captor = ArgumentCaptor.forClass(Recruiter.class);
        verify(recruiterRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getCompany()).isSameAs(existing);
        assertThat(captor.getValue().isApproved()).isFalse();                        // still needs approval
        assertThat(existing.getWebsite()).isEqualTo("https://original.example.test"); // registrant data ignored
        assertThat(existing.isVerified()).isTrue();
    }

    @Test
    void rejectsADuplicateRecruiterEmail() {
        when(userRepository.existsByEmailIgnoreCase("meera@technova.test")).thenReturn(true);

        assertThatThrownBy(() -> service.registerRecruiter(recruiterRequest("meera@technova.test", PASSWORD, "TechNova")))
                .isInstanceOf(DuplicateResourceException.class);
        verify(companyRepository, never()).saveAndFlush(any());
    }

    @Test
    void turnsAConcurrentCompanyCreationConflictInto409() {
        saveGivesIds();
        when(companyRepository.findByNameIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(companyRepository.saveAndFlush(any(Company.class))).thenThrow(new DataIntegrityViolationException("uk_companies_name"));

        assertThatThrownBy(() -> service.registerRecruiter(recruiterRequest("meera@technova.test", PASSWORD, "NewCo")))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageNotContaining("uk_companies_name");
        verify(recruiterRepository, never()).saveAndFlush(any());
    }

    // ------------------------------------------------------------------ login

    @Test
    void loginSucceedsAndIssuesAValidTokenForThatUser() {
        User user = storedUser("aarav@placemate.test", UserRole.STUDENT, true);
        when(userRepository.findByEmailIgnoreCase("aarav@placemate.test")).thenReturn(Optional.of(user));
        Student profile = new Student();
        profile.setFullName("Aarav Sharma");
        when(studentRepository.findByUserId(7L)).thenReturn(Optional.of(profile));

        AuthResponse response = service.login(new LoginRequest("  AARAV@placemate.test ", PASSWORD)); // case/space-insensitive

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInSeconds()).isEqualTo(3600);
        assertThat(jwtUtil.isTokenValid(response.token(), "aarav@placemate.test")).isTrue();
        assertThat(jwtUtil.extractUserId(response.token())).isEqualTo(7L);
        assertThat(response.user().fullName()).isEqualTo("Aarav Sharma");
        assertThat(response.user().role()).isEqualTo(UserRole.STUDENT);
    }

    @Test
    void loginShowsTheApprovedFlagForRecruiters() {
        User user = storedUser("meera@technova.test", UserRole.RECRUITER, true);
        when(userRepository.findByEmailIgnoreCase("meera@technova.test")).thenReturn(Optional.of(user));
        Recruiter recruiter = new Recruiter();
        recruiter.setFullName("Meera Nair");
        when(recruiterRepository.findByUserId(7L)).thenReturn(Optional.of(recruiter));

        assertThat(service.login(new LoginRequest("meera@technova.test", PASSWORD)).user().approved()).isFalse();
    }

    @Test
    void wrongPasswordGivesTheGenericMessage() {
        when(userRepository.findByEmailIgnoreCase("aarav@placemate.test"))
                .thenReturn(Optional.of(storedUser("aarav@placemate.test", UserRole.STUDENT, true)));

        assertThatThrownBy(() -> service.login(new LoginRequest("aarav@placemate.test", "Wr0ng!Password")))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Invalid email or password");
    }

    @Test
    void unknownEmailGivesTheSameMessageAndStillSpendsAPasswordHashingRound() {
        when(userRepository.findByEmailIgnoreCase("ghost@placemate.test")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("ghost@placemate.test", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Invalid email or password");
        verify(passwordEncoder).matches(eq(PASSWORD), anyString()); // timing equalisation against a dummy hash
    }

    @Test
    void disabledAccountWithAWrongPasswordDoesNotRevealThatItIsDisabled() {
        when(userRepository.findByEmailIgnoreCase("off@placemate.test"))
                .thenReturn(Optional.of(storedUser("off@placemate.test", UserRole.STUDENT, false)));

        assertThatThrownBy(() -> service.login(new LoginRequest("off@placemate.test", "Wr0ng!Password")))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Invalid email or password");
    }

    @Test
    void disabledAccountIsReportedOnlyAfterTheCorrectPassword() {
        when(userRepository.findByEmailIgnoreCase("off@placemate.test"))
                .thenReturn(Optional.of(storedUser("off@placemate.test", UserRole.STUDENT, false)));

        assertThatThrownBy(() -> service.login(new LoginRequest("off@placemate.test", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Account is disabled");
    }

    @Test
    void passwordsOver72BytesCanNeverLogIn() {
        User user = storedUser("aarav@placemate.test", UserRole.STUDENT, true);
        when(userRepository.findByEmailIgnoreCase("aarav@placemate.test")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.login(new LoginRequest("aarav@placemate.test", "Aa1!" + "x".repeat(100))))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    // ------------------------------------------------------------------ current user

    @Test
    void currentUserOfAnAdminHasNeitherNameNorApprovedFlag() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(storedUser("admin@placemate.test", UserRole.ADMIN, true)));

        UserResponse response = service.getCurrentUser(7L);

        assertThat(response.role()).isEqualTo(UserRole.ADMIN);
        assertThat(response.fullName()).isNull();
        assertThat(response.approved()).isNull();
    }

    @Test
    void currentUserThatNoLongerExistsIs404() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCurrentUser(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    // ------------------------------------------------------------------ change password

    @Test
    void changesThePasswordAndStoresOnlyTheNewHash() {
        User user = storedUser("aarav@placemate.test", UserRole.STUDENT, true);
        String oldHash = user.getPasswordHash();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));

        service.changePassword(7L, new ChangePasswordRequest(PASSWORD, "N3w!Passw0rd"));

        assertThat(user.getPasswordHash()).isNotEqualTo(oldHash).startsWith("$2");
        assertThat(passwordEncoder.matches("N3w!Passw0rd", user.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(PASSWORD, user.getPasswordHash())).isFalse(); // old password rejected
        verify(userRepository).save(user);
    }

    @Test
    void wrongCurrentPasswordIsRefused() {
        User user = storedUser("aarav@placemate.test", UserRole.STUDENT, true);
        String oldHash = user.getPasswordHash();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.changePassword(7L, new ChangePasswordRequest("Wr0ng!Password", "N3w!Passw0rd")))
                .isInstanceOf(BadRequestException.class).hasMessage("Current password is incorrect");
        assertThat(user.getPasswordHash()).isEqualTo(oldHash);
        verify(userRepository, never()).save(any());
    }

    @Test
    void weakNewPasswordIsRefused() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(storedUser("aarav@placemate.test", UserRole.STUDENT, true)));

        assertThatThrownBy(() -> service.changePassword(7L, new ChangePasswordRequest(PASSWORD, "weak")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void newPasswordContainingTheEmailNameIsRefused() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(storedUser("aarav.sharma@placemate.test", UserRole.STUDENT, true)));

        assertThatThrownBy(() -> service.changePassword(7L, new ChangePasswordRequest(PASSWORD, "My-Aarav.Sharma-9!")))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("email");
    }

    @Test
    void newPasswordMustDifferFromTheCurrentOne() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(storedUser("aarav@placemate.test", UserRole.STUDENT, true)));

        assertThatThrownBy(() -> service.changePassword(7L, new ChangePasswordRequest(PASSWORD, PASSWORD)))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("different");
    }

    @Test
    void changePasswordForAMissingUserIs404() {
        when(userRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changePassword(5L, new ChangePasswordRequest(PASSWORD, "N3w!Passw0rd")))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
