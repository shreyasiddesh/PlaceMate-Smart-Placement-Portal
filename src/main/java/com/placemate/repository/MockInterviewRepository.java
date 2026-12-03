package com.placemate.repository;

import com.placemate.entity.MockInterview;
import com.placemate.entity.enums.InterviewStatus;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MockInterviewRepository extends JpaRepository<MockInterview, Long> {

    Page<MockInterview> findByStudentId(Long studentId, Pageable pageable);

    List<MockInterview> findByStudentIdAndStatus(Long studentId, InterviewStatus status);

    long countByStatus(InterviewStatus status);
}
