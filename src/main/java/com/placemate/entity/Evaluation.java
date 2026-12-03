package com.placemate.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Rubric score of ONE answer. The four sub-scores are POINTS (keyword max 50, completeness 20, clarity 15,
 * time 15) and totalScore is their sum (0-100).
 * evaluator == null means the rule-based engine scored it; otherwise an admin overrode it.
 */
@Entity
@Table(name = "evaluations")
@Getter
@Setter
@NoArgsConstructor
public class Evaluation extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "answer_id", nullable = false, unique = true)
    private InterviewAnswer answer;

    @Column(name = "keyword_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal keywordScore = BigDecimal.ZERO;

    @Column(name = "completeness_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal completenessScore = BigDecimal.ZERO;

    @Column(name = "clarity_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal clarityScore = BigDecimal.ZERO;

    @Column(name = "time_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal timeScore = BigDecimal.ZERO;

    @Column(name = "total_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal totalScore = BigDecimal.ZERO;

    @Column(length = 2000)
    private String feedback;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evaluator_id")
    private User evaluator;

    @Column(nullable = false)
    private boolean overridden = false;
}
