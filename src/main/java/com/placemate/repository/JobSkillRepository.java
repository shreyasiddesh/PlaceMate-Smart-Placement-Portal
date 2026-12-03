package com.placemate.repository;

import com.placemate.entity.JobSkill;
import com.placemate.entity.JobSkillId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobSkillRepository extends JpaRepository<JobSkill, JobSkillId> {

    List<JobSkill> findByJobId(Long jobId);

    List<JobSkill> findBySkillId(Long skillId);
}
