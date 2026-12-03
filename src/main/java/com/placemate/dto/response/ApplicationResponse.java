package com.placemate.dto.response;

import com.placemate.entity.enums.ApplicationStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One application, shown to the student who made it and to the recruiter/admin who reviews it. */
public record ApplicationResponse(
        Long id,
        Long jobId,
        String jobTitle,
        String companyName,
        String studentName,
        String studentEmail,
        String studentBranch,
        BigDecimal studentCgpa,
        ApplicationStatus status,
        String remarks,
        LocalDateTime appliedAt,
        LocalDateTime updatedAt) {
}
