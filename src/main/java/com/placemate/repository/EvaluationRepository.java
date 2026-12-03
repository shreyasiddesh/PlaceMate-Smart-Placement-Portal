package com.placemate.repository;

import com.placemate.entity.Evaluation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {

    Optional<Evaluation> findByAnswerId(Long answerId);

    /** Navigates Evaluation -> answer -> mockInterview -> id (Spring Data resolves the nested path). */
    List<Evaluation> findByAnswerMockInterviewId(Long mockInterviewId);
}
