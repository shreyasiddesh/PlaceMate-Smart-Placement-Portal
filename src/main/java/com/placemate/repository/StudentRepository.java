package com.placemate.repository;

import com.placemate.entity.Student;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByUserId(Long userId);

    Optional<Student> findByRollNo(String rollNo);

    boolean existsByRollNo(String rollNo);

    Page<Student> findByBranchIgnoreCase(String branch, Pageable pageable);
}
