package com.placemate.repository;

import com.placemate.entity.StudentProject;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentProjectRepository extends JpaRepository<StudentProject, Long> {

    List<StudentProject> findByStudentId(Long studentId);
}
