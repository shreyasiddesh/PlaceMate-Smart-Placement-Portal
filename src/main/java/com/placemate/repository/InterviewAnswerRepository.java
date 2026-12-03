package com.placemate.repository;

import com.placemate.entity.InterviewAnswer;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewAnswerRepository extends JpaRepository<InterviewAnswer, Long> {

    List<InterviewAnswer> findByMockInterviewId(Long mockInterviewId);

    Optional<InterviewAnswer> findByMockInterviewIdAndQuestionId(Long mockInterviewId, Long questionId);
}
