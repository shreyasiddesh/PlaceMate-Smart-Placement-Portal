package com.placemate.repository;

import com.placemate.entity.Job;
import com.placemate.entity.enums.JobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Pageable parameters give us pagination and sorting for free (?page=0&size=10&sort=title). */
public interface JobRepository extends JpaRepository<Job, Long> {

    Page<Job> findByStatus(JobStatus status, Pageable pageable);

    Page<Job> findByStatusAndTitleContainingIgnoreCase(JobStatus status, String keyword, Pageable pageable);

    Page<Job> findByCompanyId(Long companyId, Pageable pageable);

    Page<Job> findByPostedById(Long userId, Pageable pageable);
}
