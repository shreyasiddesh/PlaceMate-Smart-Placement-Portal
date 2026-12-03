package com.placemate.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A question inside an interview session and the student's answer (null until answered). */
@Entity
@Table(name = "interview_answers",
        uniqueConstraints = @UniqueConstraint(name = "uk_ia_interview_question", columnNames = {"mock_interview_id", "question_id"}))
@Getter
@Setter
@NoArgsConstructor
public class InterviewAnswer extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mock_interview_id", nullable = false)
    private MockInterview mockInterview;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private InterviewQuestion question;

    @Column(name = "answer_text", length = 4000)
    private String answerText;

    @Column(name = "time_taken_sec")
    private Integer timeTakenSec;

    @Column(name = "answered_at")
    private LocalDateTime answeredAt;
}
