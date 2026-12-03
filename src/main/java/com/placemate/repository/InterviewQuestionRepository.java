package com.placemate.repository;

import com.placemate.entity.InterviewQuestion;
import com.placemate.entity.enums.QuestionCategory;
import com.placemate.entity.enums.QuestionDifficulty;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewQuestionRepository extends JpaRepository<InterviewQuestion, Long> {

    List<InterviewQuestion> findByActiveTrue();

    List<InterviewQuestion> findByCategoryAndActiveTrue(QuestionCategory category);

    List<InterviewQuestion> findByCategoryAndDifficultyAndActiveTrue(QuestionCategory category, QuestionDifficulty difficulty);

    Page<InterviewQuestion> findByCategory(QuestionCategory category, Pageable pageable);

    long countByCategoryAndActiveTrue(QuestionCategory category);
}
