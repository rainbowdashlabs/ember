/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.MemberPermissionResolver;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.TestStatus;
import io.javalin.http.Context;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.queryInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * Ownership and state preconditions shared by the quiz route classes. Keeps the
 * blanket-404 policy for cross-station lookups in one place instead of repeating it in
 * every handler.
 */
@Singleton
public class QuizRouteGuards {

    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final QuizTestService testService;
    private final QuizAttemptService attemptService;
    private final QuizQuestionPictureService pictureService;
    private final GuardianPolicy guardianPolicy;
    private final MemberPermissionResolver permissions;

    @Inject
    public QuizRouteGuards(
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            QuizTestService testService,
            QuizAttemptService attemptService,
            QuizQuestionPictureService pictureService,
            GuardianPolicy guardianPolicy,
            MemberPermissionResolver permissions) {
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.testService = testService;
        this.attemptService = attemptService;
        this.pictureService = pictureService;
        this.guardianPolicy = guardianPolicy;
        this.permissions = permissions;
    }

    /**
     * The member a test is written for: the reader, or a member in their care named by the {@code memberId} query, as a
     * guardian writes a test for a ward. Access is then judged as for that member, with their own permissions, not the
     * guardian's.
     */
    public ActingMember requireActingMember(Context ctx, StationSession session) {
        Integer memberId = queryInt(ctx, "memberId", QuizRefusal.QUIZ_NOT_IN_YOUR_CARE);
        int self = session.member().id();
        if (memberId == null || memberId == self)
            return new ActingMember(self, session.user().permissions());
        if (!guardianPolicy.mayActFor(session.user(), memberId)) throw QuizRefusal.QUIZ_NOT_IN_YOUR_CARE.raise();
        return new ActingMember(memberId, permissions.resolve(memberId));
    }

    /**
     * @param memberId    the member the test is written for
     * @param permissions what that member may do, which decides their access to the test
     */
    public record ActingMember(int memberId, Set<StationPermission> permissions) {}

    /**
     * Loads a quiz catalog and asserts it belongs to the caller's station, returning it. Answers
     * 404 when absent or owned by another station.
     */
    public QuizCatalog requireOwnedCatalog(Context ctx, int catalogId) {
        return requireOwnedOrNotFound(ctx, catalogId, catalogService::findCatalog, QuizCatalog::stationId);
    }

    /**
     * Loads a quiz category and asserts it belongs to the caller's station, returning it. Answers
     * 404 when absent or owned by another station.
     */
    public QuizCategory requireOwnedCategory(Context ctx, int categoryId) {
        return requireOwnedOrNotFound(ctx, categoryId, catalogService::findCategory, QuizCategory::stationId);
    }

    /**
     * Loads a question and asserts its catalog belongs to the caller's station, returning it.
     */
    public QuizQuestion requireOwnedQuestion(Context ctx, int questionId) {
        var question = questionService.findQuestion(questionId).orElseThrow(QuizRefusal.QUIZ_QUESTION_NOT_HERE::raise);
        requireOwnedCatalog(ctx, question.catalogId());
        return question;
    }

    /**
     * Loads the question picture with a key among the caller's station's catalogs. A missing picture
     * and one of another station answer the same 404.
     */
    public QuizQuestionPicture requireOwnedPicture(Context ctx, UUID key) {
        Integer stationId = UserSession.from(ctx).stationId();
        if (stationId == null) throw GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise();
        return pictureService.findInStation(key, stationId).orElseThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS::raise);
    }

    /**
     * Loads a test and asserts it belongs to the caller's station, returning it. Answers 404
     * when absent or owned by another station.
     */
    public QuizTest requireOwnedTest(Context ctx, int testId) {
        return requireOwnedOrNotFound(ctx, testId, testService::findTest, QuizTest::stationId);
    }

    /**
     * Loads an attempt and asserts its test belongs to the caller's station, returning it.
     */
    public QuizTestAttempt requireOwnedAttempt(Context ctx, int attemptId) {
        var attempt = attemptService.findAttemptById(attemptId).orElseThrow(QuizRefusal.QUIZ_ATTEMPT_NOT_HERE::raise);
        requireOwnedTest(ctx, attempt.testId());
        return attempt;
    }

    /**
     * Loads the test named by the {@code id} path parameter, asserts it belongs to the caller's
     * station and is not active, returning it. Answers 404 when absent or owned by another
     * station and 400 when the test is active.
     */
    public QuizTest requireModifiableTest(Context ctx) {
        var test = requireOwnedTest(ctx, pathInt(ctx, "id"));
        if (test.status() == TestStatus.ACTIVE) throw QuizRefusal.QUIZ_TEST_RUNNING_CANNOT_CHANGE.raise();
        return test;
    }

    /**
     * Loads the attempt named by the {@code id} path parameter and asserts it belongs to the
     * calling member or to a member in their care, returning it. Answers 404 when absent and 403
     * when the attempt belongs to anybody else.
     */
    public QuizTestAttempt requireMemberAttempt(Context ctx, StationSession session) {
        int attemptId = pathInt(ctx, "id");
        var attempt = attemptService
                .findAttemptById(attemptId)
                .orElseThrow(QuizRefusal.QUIZ_ATTEMPT_NOT_HERE_FOR_MEMBER::raise);
        if (!guardianPolicy.mayActFor(session.user(), attempt.memberId())) {
            throw QuizRefusal.QUIZ_ATTEMPT_NOT_YOURS.raise();
        }
        return attempt;
    }
}
