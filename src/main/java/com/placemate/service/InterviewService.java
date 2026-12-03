package com.placemate.service;

import com.placemate.dto.request.StartInterviewRequest;
import com.placemate.dto.request.SubmitInterviewRequest;
import com.placemate.dto.response.InterviewResponse;
import com.placemate.dto.response.InterviewResponse.QuestionItem;
import com.placemate.dto.response.InterviewSummary;
import com.placemate.dto.response.PageResponse;
import com.placemate.entity.Evaluation;
import com.placemate.entity.InterviewAnswer;
import com.placemate.entity.InterviewQuestion;
import com.placemate.entity.MockInterview;
import com.placemate.entity.Student;
import com.placemate.entity.enums.InterviewStatus;
import com.placemate.entity.enums.InterviewType;
import com.placemate.entity.enums.QuestionCategory;
import com.placemate.evaluation.EvaluationResult;
import com.placemate.evaluation.RuleBasedEvaluator;
import com.placemate.exception.BadRequestException;
import com.placemate.exception.ResourceNotFoundException;
import com.placemate.repository.EvaluationRepository;
import com.placemate.repository.InterviewQuestionRepository;
import com.placemate.repository.MockInterviewRepository;
import com.placemate.repository.StudentRepository;
import com.placemate.security.AuthenticatedUser;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Timed mock interviews. Flow: start (random questions from the bank, session + empty answer rows saved) ->
 * submit (all answers scored by RuleBasedEvaluator, evaluations and the overall score saved) -> view result.
 * A session is private to the student who started it.
 */
@Service
public class InterviewService {

    private static final Logger log = LoggerFactory.getLogger(InterviewService.class);
    private static final int DEFAULT_QUESTION_COUNT = 5;
    private static final int GRACE_SECONDS = 60;

    private final MockInterviewRepository interviewRepository;
    private final InterviewQuestionRepository questionRepository;
    private final EvaluationRepository evaluationRepository;
    private final StudentRepository studentRepository;
    private final RuleBasedEvaluator evaluator;

    public InterviewService(MockInterviewRepository interviewRepository, InterviewQuestionRepository questionRepository,
            EvaluationRepository evaluationRepository, StudentRepository studentRepository, RuleBasedEvaluator evaluator) {
        this.interviewRepository = interviewRepository;
        this.questionRepository = questionRepository;
        this.evaluationRepository = evaluationRepository;
        this.studentRepository = studentRepository;
        this.evaluator = evaluator;
    }

    // ------------------------------------------------------------------ start

    @Transactional
    public InterviewResponse start(StartInterviewRequest request, AuthenticatedUser actor) {
        Student student = studentOf(actor);
        QuestionCategory category = request.category();
        int count = request.count() == null ? DEFAULT_QUESTION_COUNT : request.count();

        // no category = a technical mix (HR questions only when HR is chosen explicitly)
        List<InterviewQuestion> pool = new ArrayList<>(category == null
                ? questionRepository.findByActiveTrue().stream().filter(q -> q.getCategory() != QuestionCategory.HR).toList()
                : questionRepository.findByCategoryAndActiveTrue(category));
        if (pool.isEmpty()) {
            throw new BadRequestException("No questions are available for this category");
        }
        Collections.shuffle(pool);
        List<InterviewQuestion> selected = pool.subList(0, Math.min(count, pool.size()));

        int totalSeconds = selected.stream().mapToInt(InterviewQuestion::getTimeLimitSec).sum();
        MockInterview interview = new MockInterview();
        interview.setStudent(student);
        interview.setInterviewType(category == QuestionCategory.HR ? InterviewType.HR : InterviewType.TECHNICAL);
        interview.setStatus(InterviewStatus.IN_PROGRESS);
        interview.setStartedAt(LocalDateTime.now());
        interview.setDurationMin(Math.max(5, (int) Math.ceil(totalSeconds / 60.0)));
        for (InterviewQuestion question : selected) {
            InterviewAnswer answer = new InterviewAnswer();
            answer.setMockInterview(interview);
            answer.setQuestion(question);
            interview.getAnswers().add(answer);
        }
        interviewRepository.saveAndFlush(interview); // cascades to the empty answer rows
        log.info("Interview started (id={}, student id={}, questions={})", interview.getId(), student.getId(), selected.size());
        return toResponse(interview);
    }

    // ------------------------------------------------------------------ submit and evaluate

    /** noRollbackFor: when time is over we must KEEP the EXPIRED status we just saved while still answering 400. */
    @Transactional(noRollbackFor = BadRequestException.class)
    public InterviewResponse submit(Long id, SubmitInterviewRequest request, AuthenticatedUser actor) {
        MockInterview interview = loadOwned(id, actor);
        if (interview.getStatus() != InterviewStatus.IN_PROGRESS) {
            throw new BadRequestException("This interview was already submitted or has expired");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(deadline(interview))) {
            interview.setStatus(InterviewStatus.EXPIRED);
            interviewRepository.saveAndFlush(interview);
            throw new BadRequestException("The interview time is over");
        }

        Map<Long, SubmitInterviewRequest.AnswerItem> byQuestion = new HashMap<>();
        for (SubmitInterviewRequest.AnswerItem item : request.answers()) {
            boolean inInterview = interview.getAnswers().stream().anyMatch(a -> a.getQuestion().getId().equals(item.questionId()));
            if (!inInterview) {
                throw new BadRequestException("Question " + item.questionId() + " is not part of this interview");
            }
            if (byQuestion.put(item.questionId(), item) != null) {
                throw new BadRequestException("Question " + item.questionId() + " was answered twice");
            }
        }

        List<BigDecimal> totals = new ArrayList<>();
        Map<QuestionCategory, List<BigDecimal>> byCategory = new LinkedHashMap<>();
        for (InterviewAnswer answer : interview.getAnswers()) {
            SubmitInterviewRequest.AnswerItem item = byQuestion.get(answer.getQuestion().getId());
            String text = item == null || item.answerText() == null || item.answerText().isBlank() ? null : item.answerText().trim();
            answer.setAnswerText(text);
            answer.setTimeTakenSec(item == null ? null : item.timeTakenSec());
            answer.setAnsweredAt(text == null ? null : now);

            EvaluationResult result = evaluator.evaluate(answer.getQuestion(), text, answer.getTimeTakenSec());
            Evaluation evaluation = new Evaluation();
            evaluation.setAnswer(answer);
            evaluation.setKeywordScore(result.keywordScore());
            evaluation.setCompletenessScore(result.completenessScore());
            evaluation.setClarityScore(result.clarityScore());
            evaluation.setTimeScore(result.timeScore());
            evaluation.setTotalScore(result.totalScore());
            evaluation.setFeedback(truncate(result.feedback(), 2000));
            evaluationRepository.save(evaluation);

            totals.add(result.totalScore());
            byCategory.computeIfAbsent(answer.getQuestion().getCategory(), c -> new ArrayList<>()).add(result.totalScore());
        }

        BigDecimal overall = average(totals);
        interview.setOverallScore(overall);
        interview.setOverallFeedback(truncate(overallFeedback(overall, byCategory, totals), 2000));
        interview.setStatus(InterviewStatus.COMPLETED);
        interview.setSubmittedAt(now);
        interviewRepository.saveAndFlush(interview);
        log.info("Interview submitted (id={}, overall={})", id, overall);
        return toResponse(interview);
    }

    // ------------------------------------------------------------------ read

    @Transactional
    public InterviewResponse get(Long id, AuthenticatedUser actor) {
        MockInterview interview = loadOwned(id, actor);
        if (interview.getStatus() == InterviewStatus.IN_PROGRESS && LocalDateTime.now().isAfter(deadline(interview))) {
            interview.setStatus(InterviewStatus.EXPIRED); // nobody submitted in time
            interviewRepository.saveAndFlush(interview);
        }
        return toResponse(interview);
    }

    @Transactional(readOnly = true)
    public PageResponse<InterviewSummary> history(AuthenticatedUser actor, Pageable pageable) {
        Student student = studentOf(actor);
        return PageResponse.from(interviewRepository.findByStudentId(student.getId(), pageable).map(i -> new InterviewSummary(
                i.getId(), i.getInterviewType(), i.getStatus(), i.getStartedAt(), i.getSubmittedAt(), i.getOverallScore(),
                i.getAnswers().size())));
    }

    // ------------------------------------------------------------------ helpers

    private Student studentOf(AuthenticatedUser actor) {
        return studentRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found"));
    }

    /** Someone else's interview looks exactly like a missing one. */
    private MockInterview loadOwned(Long id, AuthenticatedUser actor) {
        Student student = studentOf(actor);
        MockInterview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        if (!interview.getStudent().getId().equals(student.getId())) {
            throw new ResourceNotFoundException("Interview not found");
        }
        return interview;
    }

    private static LocalDateTime deadline(MockInterview interview) {
        return interview.getStartedAt().plusMinutes(interview.getDurationMin()).plusSeconds(GRACE_SECONDS);
    }

    private static BigDecimal average(List<BigDecimal> values) {
        if (values.isEmpty()) {
            return BigDecimal.ZERO.setScale(2);
        }
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP);
    }

    private static String overallFeedback(BigDecimal overall, Map<QuestionCategory, List<BigDecimal>> byCategory, List<BigDecimal> totals) {
        double score = overall.doubleValue();
        String band = score >= 80 ? "Excellent performance." : score >= 60 ? "Good job, with room to improve."
                : score >= 40 ? "Fair attempt; more practice is needed." : "Needs improvement; study the model answers below.";
        long answered = totals.stream().filter(t -> t.signum() > 0).count();

        String weak = byCategory.entrySet().stream()
                .map(e -> Map.entry(e.getKey(), average(e.getValue())))
                .filter(e -> e.getValue().doubleValue() < 60)
                .sorted(Map.Entry.comparingByValue())
                .map(e -> e.getKey() + " (" + e.getValue().stripTrailingZeros().toPlainString() + "%)")
                .collect(Collectors.joining(", "));
        return band + " You scored on " + answered + " of " + totals.size() + " questions."
                + (weak.isEmpty() ? " All categories are above 60%." : " Focus your revision on: " + weak + ".");
    }

    private static String truncate(String text, int max) {
        return text == null || text.length() <= max ? text : text.substring(0, max);
    }

    private InterviewResponse toResponse(MockInterview interview) {
        boolean completed = interview.getStatus() == InterviewStatus.COMPLETED;
        Map<Long, Evaluation> evaluations = completed
                ? evaluationRepository.findByAnswerMockInterviewId(interview.getId()).stream()
                        .collect(Collectors.toMap(e -> e.getAnswer().getId(), e -> e))
                : Map.of();

        List<QuestionItem> items = interview.getAnswers().stream()
                .sorted(Comparator.comparing(InterviewAnswer::getId))
                .map(answer -> {
                    InterviewQuestion q = answer.getQuestion();
                    Evaluation e = evaluations.get(answer.getId());
                    return new QuestionItem(q.getId(), q.getCategory(), q.getDifficulty(), q.getQuestionText(), q.getTimeLimitSec(),
                            answer.getAnswerText(), answer.getTimeTakenSec(),
                            e == null ? null : e.getTotalScore(), e == null ? null : e.getKeywordScore(),
                            e == null ? null : e.getCompletenessScore(), e == null ? null : e.getClarityScore(),
                            e == null ? null : e.getTimeScore(), e == null ? null : e.getFeedback(),
                            completed ? q.getModelAnswer() : null);
                }).toList();

        Long remaining = interview.getStatus() == InterviewStatus.IN_PROGRESS
                ? Math.max(0, Duration.between(LocalDateTime.now(), interview.getStartedAt().plusMinutes(interview.getDurationMin())).getSeconds())
                : null;
        return new InterviewResponse(interview.getId(), interview.getInterviewType(), interview.getStatus(),
                interview.getStartedAt(), interview.getSubmittedAt(), interview.getDurationMin(), remaining,
                interview.getOverallScore(), interview.getOverallFeedback(), items);
    }
}
