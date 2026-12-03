package com.placemate.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One education record (10th, 12th, B.Tech ...) of a student. */
@Entity
@Table(name = "student_education")
@Getter
@Setter
@NoArgsConstructor
public class StudentEducation extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(nullable = false, length = 40)
    private String level;

    @Column(nullable = false, length = 150)
    private String institution;

    @Column(name = "board_university", length = 150)
    private String boardUniversity;

    @Column(precision = 5, scale = 2)
    private BigDecimal percentage;

    @Column(name = "year_of_passing")
    private Integer yearOfPassing;
}
