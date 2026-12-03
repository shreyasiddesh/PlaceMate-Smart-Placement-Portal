package com.placemate.entity;

import com.placemate.entity.enums.InterviewType;
import com.placemate.entity.enums.QuestionCategory;
import com.placemate.entity.enums.QuestionDifficulty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A question in the mock-interview bank. expectedKeywords drives the rule-based scoring in Phase 8. */
@Entity
@Table(name = "interview_questions")
@Getter
@Setter
@NoArgsConstructor
public class InterviewQuestion extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuestionCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "interview_type", nullable = false, length = 20)
    private InterviewType interviewType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuestionDifficulty difficulty;

    @Column(name = "question_text", nullable = false, length = 1000)
    private String questionText;

    @Column(name = "model_answer", length = 4000)
    private String modelAnswer;

    /** Comma separated keywords an ideal answer should contain. */
    @Column(name = "expected_keywords", length = 1000)
    private String expectedKeywords;

    @Column(name = "max_score", nullable = false)
    private int maxScore = 10;

    @Column(name = "time_limit_sec", nullable = false)
    private int timeLimitSec = 120;

    @Column(nullable = false)
    private boolean active = true;
}
