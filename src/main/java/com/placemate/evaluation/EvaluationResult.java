package com.placemate.evaluation;

import java.math.BigDecimal;

/** Score breakdown of one answer. The four parts add up to total (0-100). */
public record EvaluationResult(
        BigDecimal keywordScore,
        BigDecimal completenessScore,
        BigDecimal clarityScore,
        BigDecimal timeScore,
        BigDecimal totalScore,
        String feedback) {
}
