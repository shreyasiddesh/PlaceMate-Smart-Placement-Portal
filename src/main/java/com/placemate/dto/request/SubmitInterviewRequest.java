package com.placemate.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Body of POST /api/student/interviews/{id}/submit: all answers at once. Unanswered questions may be left out. */
public record SubmitInterviewRequest(@NotEmpty @Size(max = 20) List<@Valid @NotNull AnswerItem> answers) {

    public record AnswerItem(@NotNull Long questionId, @Size(max = 4000) String answerText, @Min(0) Integer timeTakenSec) {
    }
}
