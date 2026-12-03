package com.placemate.dto.request;

import com.placemate.entity.enums.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body for a recruiter/admin changing an application's status. */
public record StatusUpdateRequest(@NotNull ApplicationStatus status, @Size(max = 500) String remarks) {
}
