package com.placemate.service.impl;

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
import com.placemate.security.SecurityMessages;
import com.placemate.service.AuthService;
import com.placemate.validation.PasswordPolicy;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * All account business logic: registration, login, current user, change password.
 *
 * @Service marks it as a Spring-managed business-layer bean.
 * @Transactional makes a method run inside ONE database transaction: if any step throws a RuntimeException,
 * everything it saved is rolled back (e.g. a user row is never left behind without its student profile).
 *
 * The web layer already validated the request (Bean Validation), but a service must not trust its caller, so
 * the password policy is checked again here.
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final RecruiterRepository recruiterRepository;
    private final CompanyRepository companyRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /** A real BCrypt hash that matches nothing we know; used to spend the same time when the email is unknown. */
    private final String timingDummyHash;

    public AuthServiceImpl(UserRepository userRepository, StudentRepository studentRepository,
            RecruiterRepository recruiterRepository, CompanyRepository companyRepository,
            PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.recruiterRepository = recruiterRepository;
        this.companyRepository = companyRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.timingDummyHash = passwordEncoder.encode("timing-equalisation-dummy-Pa55!");
    }

    // ------------------------------------------------------------------ registration

    @Override
    @Transactional
    public UserResponse registerStudent(RegisterStudentRequest request) {
        String email = normalizeEmail(request.email());
        String rollNo = request.rollNo().trim().toUpperCase(Locale.ROOT);
        requireStrongPassword(request.password(), email);

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email is already registered");
        }
        if (studentRepository.existsByRollNo(rollNo)) {
            throw new DuplicateResourceException("Roll number is already registered");
        }

        try {
            User user = userRepository.saveAndFlush(newUser(email, request.password(), UserRole.STUDENT));

            Student student = new Student();
            student.setUser(user);
            student.setFullName(request.fullName().trim());
            student.setRollNo(rollNo);
            student.setBranch(request.branch().trim());
            student.setCgpa(request.cgpa().setScale(2, RoundingMode.HALF_UP));
            student.setGraduationYear(request.graduationYear());
            student.setPhone(request.phone().trim());
            studentRepository.saveAndFlush(student);

            log.info("Registered student (user id={})", user.getId());
            return toResponse(user, student.getFullName(), null);
        } catch (DataIntegrityViolationException ex) {
            // Two requests registered the same email / roll number at the same moment: the database constraint won.
            throw new DuplicateResourceException("Email or roll number is already registered");
        }
    }

    @Override
    @Transactional
    public UserResponse registerRecruiter(RegisterRecruiterRequest request) {
        String email = normalizeEmail(request.email());
        requireStrongPassword(request.password(), email);

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email is already registered");
        }

        try {
            User user = userRepository.saveAndFlush(newUser(email, request.password(), UserRole.RECRUITER));
            Company company = findOrCreateCompany(request);

            Recruiter recruiter = new Recruiter();
            recruiter.setUser(user);
            recruiter.setCompany(company);
            recruiter.setFullName(request.fullName().trim());
            recruiter.setPhone(request.phone().trim());
            recruiter.setDesignation(blankToNull(request.designation()));
            recruiter.setApproved(false); // an admin must approve before this recruiter can post jobs
            recruiterRepository.saveAndFlush(recruiter);

            log.info("Registered recruiter (user id={}, company id={}), awaiting approval", user.getId(), company.getId());
            return toResponse(user, recruiter.getFullName(), false);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException(
                    "Email or company is already registered; if you are registering a new company please try again");
        }
    }

    /**
     * Links the recruiter to an existing company with the same name (case-insensitive), otherwise creates a new,
     * UNVERIFIED company. Details sent for an existing company are ignored so a registrant can never overwrite
     * another company's data; the admin approval step is what controls who may represent a company.
     */
    private Company findOrCreateCompany(RegisterRecruiterRequest request) {
        String name = request.companyName().trim().replaceAll("\\s+", " ");
        Optional<Company> existing = companyRepository.findByNameIgnoreCase(name);
        if (existing.isPresent()) {
            return existing.get();
        }
        Company company = new Company();
        company.setName(name);
        company.setIndustry(blankToNull(request.companyIndustry()));
        company.setWebsite(blankToNull(request.companyWebsite()));
        company.setLocation(blankToNull(request.companyLocation()));
        company.setDescription(blankToNull(request.companyDescription()));
        company.setVerified(false);
        return companyRepository.saveAndFlush(company);
    }

    // ------------------------------------------------------------------ login

    /**
     * Order of checks matters for security:
     *  1. unknown email -> still run a BCrypt comparison against a dummy hash so the response time does not
     *     reveal whether the email exists, then fail with the generic message;
     *  2. wrong password -> the same generic message;
     *  3. ONLY after the password is correct do we look at the "enabled" flag, so nobody learns that an account
     *     is disabled without knowing its password.
     * (Spring's AuthenticationManager checks "disabled" BEFORE the password, which is why it is not used here.)
     * Passwords over 72 bytes can never match, because StrictBcryptPasswordEncoder refuses them.
     */
    @Override
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        Optional<User> found = userRepository.findByEmailIgnoreCase(email);

        if (found.isEmpty()) {
            passwordEncoder.matches(request.password(), timingDummyHash);
            log.warn("Failed login: unknown account");
            throw new InvalidCredentialsException();
        }
        User user = found.get();
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.warn("Failed login: wrong password (user id={})", user.getId());
            throw new InvalidCredentialsException();
        }
        if (!user.isEnabled()) {
            log.warn("Login refused: account disabled (user id={})", user.getId());
            throw new InvalidCredentialsException(SecurityMessages.ACCOUNT_DISABLED);
        }

        String token = jwtUtil.generateToken(user.getId(), user.getEmail(), user.getRole());
        log.info("Login successful (user id={}, role={})", user.getId(), user.getRole());
        return AuthResponse.bearer(token, jwtUtil.getTokenLifetimeSeconds(), toResponse(user));
    }

    // ------------------------------------------------------------------ current user and password change

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        return toResponse(loadUser(userId));
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = loadUser(userId);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        requireStrongPassword(request.newPassword(), user.getEmail());
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from the current password");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        log.info("Password changed (user id={})", user.getId());
    }

    // ------------------------------------------------------------------ helpers

    private User loadUser(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private User newUser(String email, String rawPassword, UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword)); // only the hash is ever stored
        user.setRole(role);
        user.setEnabled(true);
        return user;
    }

    /** Emails are stored trimmed and lower-case so "A@x.com" and "a@x.com" are the same account. */
    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static void requireStrongPassword(String password, String email) {
        List<String> problems = PasswordPolicy.violations(password, email);
        if (!problems.isEmpty()) {
            throw new BadRequestException(String.join("; ", problems));
        }
    }

    private UserResponse toResponse(User user) {
        return switch (user.getRole()) {
            case STUDENT -> toResponse(user,
                    studentRepository.findByUserId(user.getId()).map(Student::getFullName).orElse(null), null);
            case RECRUITER -> {
                Optional<Recruiter> recruiter = recruiterRepository.findByUserId(user.getId());
                yield toResponse(user, recruiter.map(Recruiter::getFullName).orElse(null),
                        recruiter.map(Recruiter::isApproved).orElse(false));
            }
            case ADMIN -> toResponse(user, null, null);
        };
    }

    private static UserResponse toResponse(User user, String fullName, Boolean approved) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRole(), fullName, approved, user.getCreatedAt());
    }
}
