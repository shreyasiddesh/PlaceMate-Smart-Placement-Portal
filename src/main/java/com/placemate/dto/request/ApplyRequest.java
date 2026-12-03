package com.placemate.dto.request;

import jakarta.validation.constraints.NotNull;

/** Body of POST /api/student/applications. */
public record ApplyRequest(@NotNull Long jobId) {
}
