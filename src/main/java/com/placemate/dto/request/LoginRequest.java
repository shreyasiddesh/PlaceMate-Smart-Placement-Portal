package com.placemate.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/auth/login. The password policy is intentionally NOT applied here (it must not
 * reveal rules or reject old passwords); we only block empty and absurdly large input.
 */
public record LoginRequest(
        @NotBlank @Size(max = 150) String email,
        @NotBlank @Size(max = 128) String password) {
}
