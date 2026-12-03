package com.placemate.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Composite primary key (student_id, skill_id) of student_skills. Must implement equals/hashCode. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class StudentSkillId implements Serializable {

    @Column(name = "student_id")
    private Long studentId;

    @Column(name = "skill_id")
    private Long skillId;

    public StudentSkillId(Long studentId, Long skillId) {
        this.studentId = studentId;
        this.skillId = skillId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StudentSkillId that)) {
            return false;
        }
        return Objects.equals(studentId, that.studentId) && Objects.equals(skillId, that.skillId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(studentId, skillId);
    }
}
