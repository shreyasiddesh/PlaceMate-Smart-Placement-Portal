package com.placemate.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.placemate.entity.enums.InterviewStatus;
import com.placemate.entity.enums.InterviewType;
import com.placemate.entity.enums.QuestionCategory;
import com.placemate.entity.enums.QuestionDifficulty;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * A mock interview session. While IN_PROGRESS only the questions are shown (never the keywords or model
 * answers); after submission each question carries its score breakdown, feedback and the model answer.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InterviewResponse(
        Long id,
        InterviewType interviewType,
        InterviewStatus status,
        LocalDateTime startedAt,
        LocalDateTime submittedAt,
        int durationMin,
        Long remainingSeconds,
        BigDecimal overallScore,
        String overallFeedback,
        List<QuestionItem> questions) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record QuestionItem(
            Long questionId,
            QuestionCategory category,
            QuestionDifficulty difficulty,
            String questionText,
            int timeLimitSec,
            String answerText,
            Integer timeTakenSec,
            BigDecimal totalScore,
            BigDecimal keywordScore,
            BigDecimal completenessScore,
            BigDecimal clarityScore,
            BigDecimal timeScore,
            String feedback,
            String modelAnswer) {
    }
}
