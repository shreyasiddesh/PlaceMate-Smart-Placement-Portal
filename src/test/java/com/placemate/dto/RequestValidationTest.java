package com.placemate.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.placemate.dto.request.ChangePasswordRequest;
import com.placemate.dto.request.LoginRequest;
import com.placemate.dto.request.RegisterRecruiterRequest;
import com.placemate.dto.request.RegisterStudentRequest;
import com.placemate.validation.PasswordPolicy;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/** Validates the request DTOs with the real Bean Validation engine (no Spring context needed). */
class RequestValidationTest {

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    private static final String PASSWORD = "Str0ng!Pass";

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    /** property name -> list of messages */
    private static Map<String, List<String>> problems(Object dto) {
        Set<ConstraintViolation<Object>> violations = VALIDATOR.validate(dto);
        return violations.stream().collect(Collectors.groupingBy(v -> v.getPropertyPath().toString(),
                TreeMap::new, Collectors.mapping(ConstraintViolation::getMessage, Collectors.toList())));
    }

    private static RegisterStudentRequest student(String fullName, String email, String password, String phone,
            String rollNo, String branch, BigDecimal cgpa, Integer year) {
        return new RegisterStudentRequest(fullName, email, password, phone, rollNo, branch, cgpa, year);
    }

    private static RegisterStudentRequest validStudent() {
        return student("Aarav Sharma", "aarav@placemate.test", PASSWORD, "9000000001", "CS2022/001", "Computer Science",
                new BigDecimal("8.45"), 2026);
    }

    private static RegisterRecruiterRequest recruiter(String fullName, String email, String password, String phone,
            String designation, String company, String website) {
        return new RegisterRecruiterRequest(fullName, email, password, phone, designation, company,
                "Software", website, "Bengaluru", "We build things");
    }

    private static RegisterRecruiterRequest validRecruiter() {
        return recruiter("Meera Nair", "meera@technova.test", PASSWORD, "+919100000001", "Talent Lead",
                "TechNova Solutions", "https://technova.example.test");
    }

    // ------------------------------------------------------------------ student

    @Test
    void validStudentRequestHasNoViolations() {
        assertThat(problems(validStudent())).isEmpty();
    }

    @Test
    void studentFullNameRules() {
        assertThat(problems(student(" ", "a@b.test", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, 2026))).containsKey("fullName");
        assertThat(problems(student("R2D2 99", "a@b.test", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, 2026))).containsKey("fullName");
        assertThat(problems(student("Mary-Anne O'Neil Jr.", "a@b.test", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, 2026))).isEmpty();
        assertThat(problems(student("A".repeat(121), "a@b.test", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, 2026))).containsKey("fullName");
    }

    @Test
    void studentEmailRules() {
        assertThat(problems(student("Aarav", "not-an-email", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, 2026))).containsKey("email");
        assertThat(problems(student("Aarav", " ", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, 2026))).containsKey("email");
        assertThat(problems(student("Aarav", "x".repeat(150) + "@b.test", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, 2026))).containsKey("email");
    }

    @Test
    void studentPasswordIsCheckedAgainstThePolicy() {
        Map<String, List<String>> result = problems(student("Aarav", "aarav@placemate.test", "weak", "9000000001", "R1", "CS", BigDecimal.ONE, 2026));
        assertThat(result.keySet()).containsExactly("password");
        assertThat(result.get("password")).contains(PasswordPolicy.MSG_TOO_SHORT, PasswordPolicy.MSG_UPPERCASE,
                PasswordPolicy.MSG_DIGIT, PasswordPolicy.MSG_SPECIAL);
    }

    @Test
    void studentPasswordContainingTheEmailNameIsReportedOnThePasswordField() {
        Map<String, List<String>> result = problems(student("Aarav", "aarav.sharma@placemate.test", "My-Aarav.Sharma-9!", "9000000001", "R1", "CS", BigDecimal.ONE, 2026));
        assertThat(result).containsOnlyKeys("password");
        assertThat(result.get("password")).containsExactly(PasswordPolicy.MSG_CONTAINS_EMAIL);
    }

    @Test
    void studentPhoneRules() {
        for (String bad : new String[] {"12345", "abcdefghij", "90000 00001", "+1234567890123456", "90000-00001"}) {
            assertThat(problems(student("Aarav", "a@b.test", PASSWORD, bad, "R1", "CS", BigDecimal.ONE, 2026)))
                    .as("phone %s", bad).containsKey("phone");
        }
        assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "+919000000001", "R1", "CS", BigDecimal.ONE, 2026))).isEmpty();
    }

    @Test
    void studentRollNumberRules() {
        assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "9000000001", "CS 2022", "CS", BigDecimal.ONE, 2026))).containsKey("rollNo");
        assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "9000000001", "R1;DROP", "CS", BigDecimal.ONE, 2026))).containsKey("rollNo");
        assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "9000000001", "R".repeat(31), "CS", BigDecimal.ONE, 2026))).containsKey("rollNo");
    }

    @Test
    void studentCgpaRules() {
        for (String bad : new String[] {"10.01", "-0.1", "8.555", "100"}) {
            assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "9000000001", "R1", "CS", new BigDecimal(bad), 2026)))
                    .as("cgpa %s", bad).containsKey("cgpa");
        }
        for (String good : new String[] {"0", "0.0", "10", "10.00", "7.5", "9.99"}) {
            assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "9000000001", "R1", "CS", new BigDecimal(good), 2026)))
                    .as("cgpa %s", good).isEmpty();
        }
        assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "9000000001", "R1", "CS", null, 2026))).containsKey("cgpa");
    }

    @Test
    void studentGraduationYearRules() {
        assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, 1999))).containsKey("graduationYear");
        assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, 2101))).containsKey("graduationYear");
        assertThat(problems(student("Aarav", "a@b.test", PASSWORD, "9000000001", "R1", "CS", BigDecimal.ONE, null))).containsKey("graduationYear");
    }

    @Test
    void studentRequiredFieldsAreAllReportedWhenEverythingIsMissing() {
        assertThat(problems(student(null, null, null, null, null, null, null, null)))
                .containsOnlyKeys("fullName", "email", "password", "phone", "rollNo", "branch", "cgpa", "graduationYear");
    }

    // ------------------------------------------------------------------ recruiter

    @Test
    void validRecruiterRequestHasNoViolations() {
        assertThat(problems(validRecruiter())).isEmpty();
    }

    @Test
    void recruiterCompanyNameIsRequired() {
        assertThat(problems(recruiter("Meera Nair", "meera@technova.test", PASSWORD, "9100000001", null, " ", null))).containsKey("companyName");
        assertThat(problems(recruiter("Meera Nair", "meera@technova.test", PASSWORD, "9100000001", null, "C".repeat(151), null))).containsKey("companyName");
    }

    @Test
    void recruiterWebsiteMustBeHttpOrEmpty() {
        assertThat(problems(recruiter("Meera Nair", "meera@technova.test", PASSWORD, "9100000001", null, "TechNova", "technova.com"))).containsKey("companyWebsite");
        assertThat(problems(recruiter("Meera Nair", "meera@technova.test", PASSWORD, "9100000001", null, "TechNova", "javascript:alert(1)"))).containsKey("companyWebsite");
        assertThat(problems(recruiter("Meera Nair", "meera@technova.test", PASSWORD, "9100000001", null, "TechNova", ""))).isEmpty();
        assertThat(problems(recruiter("Meera Nair", "meera@technova.test", PASSWORD, "9100000001", null, "TechNova", null))).isEmpty();
    }

    @Test
    void recruiterDesignationLengthIsLimited() {
        assertThat(problems(recruiter("Meera Nair", "meera@technova.test", PASSWORD, "9100000001", "D".repeat(101), "TechNova", null))).containsKey("designation");
    }

    @Test
    void recruiterPasswordRulesApplyToo() {
        assertThat(problems(recruiter("Meera Nair", "meera@technova.test", "password", "9100000001", null, "TechNova", null))).containsKey("password");
        Map<String, List<String>> result = problems(recruiter("Meera Nair", "meera.nair@technova.test", "Xx-Meera.Nair-1", "9100000001", null, "TechNova", null));
        assertThat(result.get("password")).containsExactly(PasswordPolicy.MSG_CONTAINS_EMAIL);
    }

    // ------------------------------------------------------------------ login and change password

    @Test
    void loginDoesNotApplyThePasswordPolicyButRequiresBothFields() {
        assertThat(problems(new LoginRequest("a@b.test", "short"))).isEmpty();
        assertThat(problems(new LoginRequest("", ""))).containsOnlyKeys("email", "password");
        assertThat(problems(new LoginRequest("a@b.test", "p".repeat(129)))).containsKey("password");
        assertThat(problems(new LoginRequest("e".repeat(151), "x"))).containsKey("email");
    }

    @Test
    void changePasswordRequiresCurrentPasswordAndAStrongNewOne() {
        assertThat(problems(new ChangePasswordRequest("anything", PASSWORD))).isEmpty();
        assertThat(problems(new ChangePasswordRequest("", PASSWORD))).containsOnlyKeys("currentPassword");
        assertThat(problems(new ChangePasswordRequest("anything", "weak"))).containsOnlyKeys("newPassword");
        assertThat(problems(new ChangePasswordRequest(null, null))).containsOnlyKeys("currentPassword", "newPassword");
    }
}
