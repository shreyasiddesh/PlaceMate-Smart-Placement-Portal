package com.placemate.repository;

import com.placemate.entity.StudentSkill;
import com.placemate.entity.StudentSkillId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** The second generic type is the composite key class (StudentSkillId). */
public interface StudentSkillRepository extends JpaRepository<StudentSkill, StudentSkillId> {

    List<StudentSkill> findByStudentId(Long studentId);

    List<StudentSkill> findBySkillId(Long skillId);
}
