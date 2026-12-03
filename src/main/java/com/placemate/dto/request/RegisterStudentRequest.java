package com.placemate.dto.request;

import com.placemate.validation.PasswordNotContainingEmail;
import com.placemate.validation.Patterns;
import com.placemate.validation.RegistrationCredentials;
import com.placemate.validation.StrongPassword;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Body of POST /api/auth/register/student. There is deliberately no "role" field: the endpoint decides it. */
@PasswordNotContainingEmail
public record RegisterStudentRequest(
        @NotBlank @Size(max = 120) @Pattern(regexp = Patterns.PERSON_NAME, message = "Full name may only contain letters, spaces and . ' -")
        String fullName,

        @NotBlank @Email @Size(max = 150)
        String email,

        @NotBlank @StrongPassword
        String password,

        @NotBlank @Pattern(regexp = Patterns.PHONE, message = "Phone must be 10 to 15 digits, optionally starting with +")
        String phone,

        @NotBlank @Size(max = 30) @Pattern(regexp = Patterns.ROLL_NO, message = "Roll number may only contain letters, digits, '/' and '-'")
        String rollNo,

        @NotBlank @Size(max = 80)
        String branch,

        @NotNull @DecimalMin("0.0") @DecimalMax("10.0") @Digits(integer = 2, fraction = 2, message = "CGPA may have at most 2 decimal places")
        BigDecimal cgpa,

        @NotNull @Min(2000) @Max(2100)
        Integer graduationYear) implements RegistrationCredentials {
}
