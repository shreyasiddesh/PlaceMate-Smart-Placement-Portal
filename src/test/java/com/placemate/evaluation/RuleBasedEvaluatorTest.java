package com.placemate.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.placemate.entity.InterviewQuestion;
import org.junit.jupiter.api.Test;

/** Pure unit tests of the scoring rules (no Spring, no database). */
class RuleBasedEvaluatorTest {

    private final RuleBasedEvaluator evaluator = new RuleBasedEvaluator();

    private static InterviewQuestion question() {
        InterviewQuestion q = new InterviewQuestion();
        q.setQuestionText("What are ACID properties?");
        q.setModelAnswer("Atomicity means all or nothing. Consistency keeps the database valid. Isolation keeps "
                + "concurrent transactions independent. Durability means committed data survives failures.");
        q.setExpectedKeywords("atomicity,consistency,isolation,durability,transaction");
        q.setTimeLimitSec(120);
        return q;
    }

    private static final String GOOD_ANSWER = "ACID stands for four properties of a transaction. Atomicity means a transaction "
            + "is all or nothing. Consistency keeps the database valid. Isolation keeps concurrent work independent, and "
            + "durability means committed data survives failures.";

    @Test
    void aCompleteAnswerGetsAHighScoreAndNamesNoMissingKeywords() {
        EvaluationResult result = evaluator.evaluate(question(), GOOD_ANSWER, 90);

        assertThat(result.keywordScore()).isEqualByComparingTo("50.00");
        assertThat(result.timeScore()).isEqualByComparingTo("15.00");
        assertThat(result.totalScore().doubleValue()).isGreaterThan(90);
        assertThat(result.feedback()).startsWith("Covered:").doesNotContain("Missing");
    }

    @Test
    void totalIsTheSumOfTheFourParts() {
        EvaluationResult r = evaluator.evaluate(question(), "Atomicity and durability matter in a database.", 60);

        assertThat(r.totalScore()).isEqualByComparingTo(
                r.keywordScore().add(r.completenessScore()).add(r.clarityScore()).add(r.timeScore()));
        assertThat(r.totalScore().doubleValue()).isBetween(0.0, 100.0);
    }

    @Test
    void partialKeywordCoverageIsProportionalAndMissingKeywordsAreListed() {
        // 2 of 5 keywords: atomicity + durability
        EvaluationResult r = evaluator.evaluate(question(), "Atomicity and durability matter in a database.", 60);

        assertThat(r.keywordScore()).isEqualByComparingTo("20.00"); // 2/5 * 50
        assertThat(r.feedback()).contains("Covered: atomicity, durability").contains("Missing: consistency, isolation, transaction");
    }

    @Test
    void keywordMatchingIsCaseInsensitive() {
        assertThat(evaluator.evaluate(question(), "ATOMICITY CONSISTENCY ISOLATION DURABILITY TRANSACTION", 10)
                .keywordScore()).isEqualByComparingTo("50.00");
    }

    @Test
    void aBlankAnswerScoresZeroWithAClearMessage() {
        for (String blank : new String[] {null, "", "   \n "}) {
            EvaluationResult r = evaluator.evaluate(question(), blank, 5);
            assertThat(r.totalScore()).isEqualByComparingTo("0");
            assertThat(r.feedback()).isEqualTo("No answer was submitted for this question.");
        }
    }

    @Test
    void timeScoreFallsLinearlyFromTheLimitToZeroAtDoubleTheLimit() {
        assertThat(evaluator.evaluate(question(), GOOD_ANSWER, 120).timeScore()).isEqualByComparingTo("15.00");
        assertThat(evaluator.evaluate(question(), GOOD_ANSWER, 180).timeScore()).isEqualByComparingTo("7.50");
        assertThat(evaluator.evaluate(question(), GOOD_ANSWER, 240).timeScore()).isEqualByComparingTo("0.00");
        assertThat(evaluator.evaluate(question(), GOOD_ANSWER, 999).timeScore()).isEqualByComparingTo("0.00");
        assertThat(evaluator.evaluate(question(), GOOD_ANSWER, 180).feedback()).contains("within 120 seconds");
    }

    @Test
    void aVeryShortAnswerLosesCompletenessAndGetsAdvice() {
        EvaluationResult r = evaluator.evaluate(question(), "Atomicity.", 10);

        assertThat(r.completenessScore().doubleValue()).isLessThan(5);
        assertThat(r.feedback()).contains("Add more detail");
    }

    @Test
    void repeatingTheSameWordIsPenalisedForClarity() {
        EvaluationResult repeated = evaluator.evaluate(question(), "database database database database database database database database", 10);
        EvaluationResult varied = evaluator.evaluate(question(), GOOD_ANSWER, 10);

        assertThat(repeated.clarityScore()).isLessThan(varied.clarityScore());
    }

    @Test
    void aQuestionWithoutKeywordsStillScoresWithoutFailing() {
        InterviewQuestion q = question();
        q.setExpectedKeywords(null);
        q.setModelAnswer(null);

        EvaluationResult r = evaluator.evaluate(q, GOOD_ANSWER, 30);

        assertThat(r.keywordScore()).isEqualByComparingTo("25.00"); // neutral half credit
        assertThat(r.totalScore().doubleValue()).isBetween(0.0, 100.0);
    }

    @Test
    void theSameInputAlwaysGivesTheSameScore() {
        assertThat(evaluator.evaluate(question(), GOOD_ANSWER, 100)).isEqualTo(evaluator.evaluate(question(), GOOD_ANSWER, 100));
    }
}
