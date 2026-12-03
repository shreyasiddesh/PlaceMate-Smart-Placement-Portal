package com.placemate.dto.request;

import jakarta.validation.constraints.NotNull;

/** Body of PATCH /api/admin/recruiters/{id}/approval: true = approve, false = reject (or revoke). */
public record ApprovalRequest(@NotNull Boolean approved) {
}
