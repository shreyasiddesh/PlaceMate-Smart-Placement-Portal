package com.placemate.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.placemate.entity.enums.UserRole;
import java.time.LocalDateTime;

/**
 * Safe public view of a user. It has NO password or hash field, so it cannot leak one.
 * fullName is absent for admins (they have no profile); approved is present only for recruiters.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserResponse(
        Long id,
        String email,
        UserRole role,
        String fullName,
        Boolean approved,
        LocalDateTime createdAt) {
}
