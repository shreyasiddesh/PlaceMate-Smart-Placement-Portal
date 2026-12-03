package com.placemate.repository;

import com.placemate.entity.StudentEducation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentEducationRepository extends JpaRepository<StudentEducation, Long> {

    List<StudentEducation> findByStudentIdOrderByYearOfPassingDesc(Long studentId);
}
