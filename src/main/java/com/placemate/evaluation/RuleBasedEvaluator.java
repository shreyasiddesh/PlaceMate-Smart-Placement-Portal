package com.placemate.evaluation;

import com.placemate.entity.InterviewQuestion;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Transparent, rule-based scoring of one interview answer (no AI, no external service). Every point can be
 * explained:
 *
 *   keyword coverage 50 pts : share of the question's expected keywords found in the answer
 *   completeness     20 pts : answer length compared with ~60% of the model answer length (min. 15 words)
 *   clarity          15 pts : sensible sentence length (half) and not too repetitive (half)
 *   time             15 pts : full points within the time limit, falling to 0 at twice the limit
 *
 * A blank answer scores 0. The feedback names the keywords that were found and the ones that were missed.
 */
@Component
public class RuleBasedEvaluator {

    static final double KEYWORD_POINTS = 50;
    static final double COMPLETENESS_POINTS = 20;
    static final double CLARITY_POINTS = 15;
    static final double TIME_POINTS = 15;

    public EvaluationResult evaluate(InterviewQuestion question, String answerText, Integer timeTakenSec) {
        if (answerText == null || answerText.isBlank()) {
            return new EvaluationResult(points(0), points(0), points(0), points(0), points(0),
                    "No answer was submitted for this question.");
        }
        String answer = answerText.trim();
        String lower = answer.toLowerCase(Locale.ROOT);
        String[] words = answer.split("\\s+");

        // 1. keywords
        List<String> keywords = parseKeywords(question.getExpectedKeywords());
        List<String> found = new ArrayList<>();
        List<String> missed = new ArrayList<>();
        for (String keyword : keywords) {
            boolean present = lower.contains(keyword) || lower.replace('-', ' ').contains(keyword.replace('-', ' '));
            (present ? found : missed).add(keyword);
        }
        double keywordRatio = keywords.isEmpty() ? 0.5 : (double) found.size() / keywords.size();

        // 2. completeness
        int modelWords = question.getModelAnswer() == null || question.getModelAnswer().isBlank()
                ? 0 : question.getModelAnswer().trim().split("\\s+").length;
        double targetWords = Math.max(15, modelWords * 0.6);
        double completenessRatio = Math.min(1.0, words.length / targetWords);

        // 3. clarity
        double clarityRatio = clarityRatio(answer, words);

        // 4. time
        double timeRatio = timeRatio(timeTakenSec, question.getTimeLimitSec());

        BigDecimal keywordScore = points(keywordRatio * KEYWORD_POINTS);
        BigDecimal completenessScore = points(completenessRatio * COMPLETENESS_POINTS);
        BigDecimal clarityScore = points(clarityRatio * CLARITY_POINTS);
        BigDecimal timeScore = points(timeRatio * TIME_POINTS);
        BigDecimal total = keywordScore.add(completenessScore).add(clarityScore).add(timeScore)
                .min(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);

        return new EvaluationResult(keywordScore, completenessScore, clarityScore, timeScore, total,
                feedback(found, missed, completenessRatio, clarityRatio, timeRatio, question.getTimeLimitSec()));
    }

    // ------------------------------------------------------------------ rules

    private static double clarityRatio(String answer, String[] words) {
        if (words.length < 3) {
            return 0;
        }
        int sentences = (int) Arrays.stream(answer.split("[.!?\\n]+")).filter(s -> !s.isBlank()).count();
        double averageLength = (double) words.length / Math.max(1, sentences);
        double sentenceScore = averageLength >= 4 && averageLength <= 30 ? 1.0 : 0.5;

        Set<String> distinct = new HashSet<>();
        for (String word : words) {
            distinct.add(word.toLowerCase(Locale.ROOT));
        }
        double repetitionScore = Math.min(1.0, ((double) distinct.size() / words.length) / 0.6);
        return 0.5 * sentenceScore + 0.5 * repetitionScore;
    }

    private static double timeRatio(Integer takenSec, int limitSec) {
        if (takenSec == null || takenSec <= limitSec) {
            return 1.0;
        }
        return Math.max(0.0, 1.0 - (double) (takenSec - limitSec) / limitSec);
    }

    private static List<String> parseKeywords(String expected) {
        if (expected == null || expected.isBlank()) {
            return List.of();
        }
        return Arrays.stream(expected.split(",")).map(k -> k.trim().toLowerCase(Locale.ROOT)).filter(k -> !k.isEmpty()).distinct().toList();
    }

    private static String feedback(List<String> found, List<String> missed, double completeness, double clarity,
            double time, int limitSec) {
        StringBuilder text = new StringBuilder();
        text.append("Covered: ").append(found.isEmpty() ? "none" : String.join(", ", found)).append(". ");
        if (!missed.isEmpty()) {
            text.append("Missing: ").append(String.join(", ", missed)).append(". ");
        }
        if (completeness < 0.6) {
            text.append("Add more detail; the answer is shorter than expected. ");
        }
        if (clarity < 0.6) {
            text.append("Use clear, complete sentences and avoid repeating words. ");
        }
        if (time < 1.0) {
            text.append("Try to answer within ").append(limitSec).append(" seconds.");
        }
        return text.toString().trim();
    }

    private static BigDecimal points(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
