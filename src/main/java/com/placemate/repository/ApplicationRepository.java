package com.placemate.repository;

import com.placemate.entity.Application;
import com.placemate.entity.enums.ApplicationStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    boolean existsByStudentIdAndJobId(Long studentId, Long jobId);

    Optional<Application> findByStudentIdAndJobId(Long studentId, Long jobId);

    Page<Application> findByStudentId(Long studentId, Pageable pageable);

    Page<Application> findByJobId(Long jobId, Pageable pageable);

    long countByStatus(ApplicationStatus status);
}
