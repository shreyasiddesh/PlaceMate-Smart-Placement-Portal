package com.placemate.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Many-to-many between Student and Skill, modelled as an entity because the link carries
 * extra data (proficiency). Primary key = (student_id, skill_id).
 */
@Entity
@Table(name = "student_skills")
@Getter
@Setter
@NoArgsConstructor
public class StudentSkill {

    @EmbeddedId
    private StudentSkillId id = new StudentSkillId();

    /** @MapsId copies the student's id into id.studentId, so one column serves as both PK part and FK. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("studentId")
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("skillId")
    @JoinColumn(name = "skill_id")
    private Skill skill;

    /** 1 (beginner) to 5 (expert). */
    @Column(nullable = false)
    private int proficiency = 3;

    public StudentSkill(Student student, Skill skill, int proficiency) {
        this.student = student;
        this.skill = skill;
        this.proficiency = proficiency;
        this.id = new StudentSkillId(student.getId(), skill.getId());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StudentSkill that)) {
            return false;
        }
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
