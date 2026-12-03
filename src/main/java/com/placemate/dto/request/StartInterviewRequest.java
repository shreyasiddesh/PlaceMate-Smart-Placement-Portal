package com.placemate.dto.request;

import com.placemate.entity.enums.QuestionCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Body of POST /api/student/interviews. category null = a mix of JAVA, SQL, DBMS and OOP; count defaults to 5. */
public record StartInterviewRequest(QuestionCategory category, @Min(1) @Max(10) Integer count) {
}
