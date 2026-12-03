package com.placemate.dto.request;

import com.placemate.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of PUT /api/auth/change-password. The request has no email, so the "must not contain your
 * email name" rule is applied by the service (PasswordPolicy.containsEmailLocalPart) in Phase 2D.
 */
public record ChangePasswordRequest(
        @NotBlank @Size(max = 128) String currentPassword,
        @NotBlank @StrongPassword String newPassword) {
}
