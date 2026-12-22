/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizTestAnswer;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttemptQuestion;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService.CombinedResult;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.List;

/**
 * The results of graded test attempts for the member who wrote them and for their guardians: the points, every
 * question with its solution and the answer given. A result shows only once its attempt is graded, and an attempt
 * opened again hides it until it is graded anew. Others writing the same test at that time do not hold it back.
 */
@Singleton
public class QuizResultService {
    private final QuizTestRepository testRepository;
    private final QuizAttemptService attemptService;
    private final QuizPracticalService practicalService;
    private final GuardianPolicy guardianPolicy;

    @Inject
    public QuizResultService(
            QuizTestRepository testRepository,
            QuizAttemptService attemptService,
            QuizPracticalService practicalService,
            GuardianPolicy guardianPolicy) {
        this.testRepository = testRepository;
        this.attemptService = attemptService;
        this.practicalService = practicalService;
        this.guardianPolicy = guardianPolicy;
    }

    /**
     * The graded attempts of a member at the station's tests, the latest first.
     *
     * @param session  the reader, who has to be the member or look after them
     * @param memberId the member whose results are listed
     */
    public List<QuizResultSummary> results(StationSession session, int memberId) {
        requireMayActFor(session, memberId);
        return testRepository.findGradedAttempts(memberId, session.stationId()).stream()
                .map(graded -> new QuizResultSummary(graded.attempt(), graded.testTitle(), resultOf(graded.attempt())))
                .toList();
    }

    /**
     * One graded attempt with its questions in full, the answers given and the questions changed since it was handed
     * in.
     *
     * @param stationId the station the attempt's test has to belong to
     * @param reader    the reader, who has to be the attempt's member or look after them
     * @param attemptId the attempt
     */
    public QuizResultDetail result(int stationId, UserSession reader, int attemptId) {
        var attempt =
                attemptService.findAttemptById(attemptId).orElseThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS::raise);
        var test = testRepository
                .findById(attempt.testId())
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS::raise);
        if (!guardianPolicy.mayActFor(reader, attempt.memberId())) throw GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise();
        if (attempt.status() != AttemptStatus.GRADED) throw QuizRefusal.QUIZ_RESULT_NOT_GRADED.raise();
        var view = attemptService.view(attempt);
        return new QuizResultDetail(
                attempt,
                test.title(),
                resultOf(attempt),
                view.places(),
                attemptService.findOwnAnswers(attempt.id()),
                view.questions(),
                view.orders(),
                testRepository.findQuestionsChangedAfterHandIn(attempt.id()));
    }

    private void requireMayActFor(StationSession session, int memberId) {
        if (!guardianPolicy.mayActFor(session.user(), memberId)) throw QuizRefusal.QUIZ_RESULT_NOT_YOURS.raise();
    }

    private CombinedResult resultOf(QuizTestAttempt attempt) {
        return practicalService.resultOf(attempt).withoutOffer();
    }

    /**
     * @param attempt   the graded attempt
     * @param testTitle the title of its test
     * @param result    its points over theory and practice, and whether it passed
     */
    public record QuizResultSummary(QuizTestAttempt attempt, String testTitle, CombinedResult result) {}

    /**
     * @param attempt         the graded attempt
     * @param testTitle       the title of its test
     * @param result          its points over theory and practice, and whether it passed
     * @param places          where each question stood in the attempt
     * @param answers         the answers given, with their points, without anything an AI proposed
     * @param questions       the questions in full, solutions included, as they are now
     * @param orders          the order the attempt showed each question's answers in
     * @param changedQuestionIds the questions whose content changed after the attempt was handed in
     */
    public record QuizResultDetail(
            QuizTestAttempt attempt,
            String testTitle,
            CombinedResult result,
            List<QuizTestAttemptQuestion> places,
            List<QuizTestAnswer> answers,
            List<QuizQuestion> questions,
            List<QuizAttemptOrder.QuestionOrder> orders,
            List<Integer> changedQuestionIds) {}
}
