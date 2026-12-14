/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizAnswerValue;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAnswer;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttemptQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizTestFrozenQuestion;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * A member's run through a test: the attempt itself, the answers given, and the grading
 * that follows submission.
 */
@Singleton
public class QuizAttemptService {
    private static final Logger log = LoggerFactory.getLogger(QuizAttemptService.class);

    private final QuizTestRepository testRepository;
    private final QuizQuestionService questionService;
    private final QuizAnswerGrader grader;

    @Inject
    public QuizAttemptService(
            QuizTestRepository testRepository, QuizQuestionService questionService, QuizAnswerGrader grader) {
        this.testRepository = testRepository;
        this.questionService = questionService;
        this.grader = grader;
    }

    public List<QuizTestAttempt> findAttempts(int testId) {
        return testRepository.findAttempts(testId);
    }

    /**
     * The seed an attempt shuffles the answers of its questions with.
     */
    public long seedOf(int attemptId) {
        return testRepository.findSeed(attemptId);
    }

    public Optional<QuizTestAttempt> findAttempt(int testId, int memberId) {
        return testRepository.findAttempt(testId, memberId);
    }

    public Optional<QuizTestAttempt> findAttemptById(int id) {
        return testRepository.findAttemptById(id);
    }

    /**
     * The questions of an attempt as the person writing it sees them: in their places, read once each, and in the
     * order the attempt shows their options and entries.
     */
    public AttemptView view(QuizTestAttempt attempt) {
        var attemptQuestions = findAttemptQuestions(attempt.id());
        var questions = questionService.findQuestionsByIds(attemptQuestions.stream()
                .map(QuizTestAttemptQuestion::questionId)
                .distinct()
                .toList());
        var byId = new HashMap<Integer, QuizQuestion>();
        questions.forEach(question -> byId.put(question.id(), question));
        return new AttemptView(
                attemptQuestions, questions, QuizAttemptOrder.of(seedOf(attempt.id()), attemptQuestions, byId));
    }

    /**
     * The questions of an attempt as {@link #view} reads them.
     *
     * @param places    the questions in their places in the attempt
     * @param questions every question of the attempt, read once, with their solutions
     * @param orders    the order each question shows its options and entries in
     */
    public record AttemptView(
            List<QuizTestAttemptQuestion> places,
            List<QuizQuestion> questions,
            List<QuizAttemptOrder.QuestionOrder> orders) {}

    public List<QuizTestAttemptQuestion> findAttemptQuestions(int attemptId) {
        return testRepository.findAttemptQuestions(attemptId);
    }

    public List<QuizTestAnswer> findAnswers(int attemptId) {
        return testRepository.findAnswers(attemptId);
    }

    /** The answers of an attempt as the member who gave them sees them, without any AI proposal. */
    public List<QuizTestAnswer> findOwnAnswers(int attemptId) {
        return testRepository.findAnswers(attemptId).stream()
                .map(QuizTestAnswer::withoutProposal)
                .toList();
    }

    public Optional<QuizTestAnswer> findAnswerById(int answerId) {
        return testRepository.findAnswerById(answerId);
    }

    /**
     * Opens an attempt on the question set that was frozen when the test was activated. A test that shuffles its
     * questions gives every attempt an order of its own within each section, drawn from the attempt's seed, so two
     * people sitting side by side do not see the same question at the same number. The sections keep their order,
     * and the order can be told again from the seed.
     *
     * @throws IllegalStateException if the test carries no frozen question set
     */
    public QuizTestAttempt startAttempt(int testId, int memberId) {
        var frozenQuestions = testRepository.findFrozenQuestions(testId);
        if (frozenQuestions.isEmpty()) {
            throw new IllegalStateException("Test has no frozen questions - was it activated properly?");
        }

        double totalMaxPoints = sumQuestionPoints(
                frozenQuestions.stream().map(QuizTestFrozenQuestion::questionId).toList());
        var attempt = testRepository.createAttempt(testId, memberId, totalMaxPoints);

        boolean shuffled =
                testRepository.findById(testId).map(QuizTest::shuffle).orElse(false);
        var placed = shuffled ? questionOrderOf(frozenQuestions, seedOf(attempt.id())) : frozenQuestions;
        for (int position = 0; position < placed.size(); position++) {
            var fq = placed.get(position);
            testRepository.createAttemptQuestion(attempt.id(), fq.questionId(), fq.sectionId(), position);
        }

        log.info("Started quiz attempt {} on test {} for member {}", attempt.id(), testId, memberId);
        return attempt;
    }

    /** The frozen questions in the order an attempt with this seed shows them, shuffled within their sections. */
    static List<QuizTestFrozenQuestion> questionOrderOf(List<QuizTestFrozenQuestion> frozen, long seed) {
        return SectionShuffle.within(frozen, QuizTestFrozenQuestion::sectionId, new Random(seed));
    }

    /**
     * Stores a submitted answer, validating the payload against the shape the
     * answered question's type prescribes.
     *
     * @param attemptId  the attempt the answer belongs to
     * @param questionId the answered question
     * @param answer     the raw submitted JSON payload
     * @throws IllegalArgumentException if the question is unknown or the payload does not fit its type
     */
    public void saveAnswer(int attemptId, int questionId, String answer) {
        var question = questionService
                .findQuestion(questionId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown quiz question " + questionId));
        testRepository.saveAnswer(attemptId, questionId, QuizAnswerValue.parse(question.quizQuestionType(), answer));
        log.debug("Attempt {} answered question {}", attemptId, questionId);
    }

    /**
     * Closes an attempt and scores every answer that can be graded automatically.
     */
    public boolean submitAttempt(int attemptId) {
        boolean submitted = testRepository.submitAttempt(attemptId);
        if (submitted) {
            autoGradeAnswers(attemptId);
            log.info("Submitted quiz attempt {}", attemptId);
        } else {
            log.warn("Submit for quiz attempt {} affected zero rows", attemptId);
        }
        return submitted;
    }

    /**
     * Opens a handed in attempt again, so its member can change the answers and hand it in anew. The clock starts
     * over and every grade is dropped, because the answers they were given for may change.
     *
     * @return whether the attempt was handed in and is now being written again
     */
    public boolean reopenAttempt(int attemptId) {
        boolean reopened = testRepository.reopenAttempt(attemptId);
        if (reopened) log.info("Reopened quiz attempt {}", attemptId);
        return reopened;
    }

    /** Removes an attempt with its answers, so its member starts the test from the beginning. */
    public boolean deleteAttempt(int attemptId) {
        boolean deleted = testRepository.deleteAttempt(attemptId);
        if (deleted) log.info("Deleted quiz attempt {}", attemptId);
        return deleted;
    }

    public boolean gradeAnswer(int answerId, double points) {
        boolean graded = testRepository.gradeAnswer(answerId, points);
        if (graded) {
            log.info("Graded quiz answer {} with {} points", answerId, points);
        } else {
            log.warn("Grade for quiz answer {} affected zero rows", answerId);
        }
        return graded;
    }

    /**
     * Totals the graded answers of an attempt and records the result, refreshing the
     * attainable points from the questions as they stand now.
     */
    public boolean gradeAttempt(int attemptId, int gradedBy) {
        var answers = testRepository.findAnswers(attemptId);
        double total = answers.stream()
                .filter(QuizTestAnswer::graded)
                .mapToDouble(a -> Objects.requireNonNullElse(a.points(), 0.0))
                .sum();

        testRepository.updateAttemptMaxPoints(
                attemptId,
                sumQuestionPoints(
                        answers.stream().map(QuizTestAnswer::questionId).toList()));

        boolean graded = testRepository.gradeAttempt(attemptId, total, gradedBy);
        if (graded) {
            log.info("Graded quiz attempt {} with {} points (grader member {})", attemptId, total, gradedBy);
        } else {
            log.warn("Grade for quiz attempt {} affected zero rows", attemptId);
        }
        return graded;
    }

    private void autoGradeAnswers(int attemptId) {
        var answers = testRepository.findAnswers(attemptId);
        var questions = new HashMap<Integer, QuizQuestion>();
        questionService
                .findQuestionsByIds(answers.stream()
                        .map(QuizTestAnswer::questionId)
                        .distinct()
                        .toList())
                .forEach(question -> questions.put(question.id(), question));
        for (var answer : answers) {
            var question = questions.get(answer.questionId());
            if (question == null) continue;
            double autoPoints = grader.autoGrade(question, answer.answer());
            if (autoPoints >= 0) {
                testRepository.gradeAnswer(answer.id(), autoPoints);
            }
        }
    }

    private double sumQuestionPoints(List<Integer> questionIds) {
        double total = 0;
        for (var questionId : questionIds) {
            var question = questionService.findQuestion(questionId);
            if (question.isPresent()) {
                total += question.get().points();
            }
        }
        return total;
    }
}
