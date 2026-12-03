package com.placemate.dto.request;

import com.placemate.validation.PasswordNotContainingEmail;
import com.placemate.validation.Patterns;
import com.placemate.validation.RegistrationCredentials;
import com.placemate.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/auth/register/recruiter. The company fields are flat (no nested object) to keep
 * the request simple. The recruiter starts as "not approved" until an admin approves them.
 */
@PasswordNotContainingEmail
public record RegisterRecruiterRequest(
        @NotBlank @Size(max = 120) @Pattern(regexp = Patterns.PERSON_NAME, message = "Full name may only contain letters, spaces and . ' -")
        String fullName,

        @NotBlank @Email @Size(max = 150)
        String email,

        @NotBlank @StrongPassword
        String password,

        @NotBlank @Pattern(regexp = Patterns.PHONE, message = "Phone must be 10 to 15 digits, optionally starting with +")
        String phone,

        @Size(max = 100)
        String designation,

        @NotBlank @Size(max = 150)
        String companyName,

        @Size(max = 100)
        String companyIndustry,

        @Pattern(regexp = Patterns.WEBSITE, message = "Company website must start with http:// or https://") @Size(max = 255)
        String companyWebsite,

        @Size(max = 150)
        String companyLocation,

        @Size(max = 2000)
        String companyDescription) implements RegistrationCredentials {
}
