package com.placemate.dto.response;

import com.placemate.entity.enums.InterviewStatus;
import com.placemate.entity.enums.InterviewType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One row of the student's interview history. */
public record InterviewSummary(
        Long id,
        InterviewType interviewType,
        InterviewStatus status,
        LocalDateTime startedAt,
        LocalDateTime submittedAt,
        BigDecimal overallScore,
        int questionCount) {
}
