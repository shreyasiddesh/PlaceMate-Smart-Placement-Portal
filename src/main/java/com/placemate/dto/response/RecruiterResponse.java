package com.placemate.dto.response;

import java.time.LocalDateTime;

/** What an admin sees about a recruiter. No password hash; "id" is the recruiter id used in admin URLs. */
public record RecruiterResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        String designation,
        String companyName,
        boolean approved,
        boolean accountEnabled,
        LocalDateTime createdAt) {
}
