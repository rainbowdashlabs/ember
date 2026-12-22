/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizTestAnswer;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttemptQuestion;
import dev.chojo.ember.feature.quiz.service.QuizAttemptOrder;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizTestAccessService;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * Endpoints around taking and reviewing a test: starting an attempt, saving and
 * submitting answers, and the reviewer-facing attempt listing and grading.
 */
@Singleton
public class QuizAttemptRoutes implements Routes {

    private final QuizAttemptService attemptService;
    private final QuizTestAccessService accessService;
    private final QuizQuestionService questionService;
    private final QuizRouteGuards guards;
    private final MemberIdentityFactory memberIdentityFactory;
    private final QuizPracticalService practicalService;

    @Inject
    public QuizAttemptRoutes(
            QuizAttemptService attemptService,
            QuizTestAccessService accessService,
            QuizQuestionService questionService,
            QuizRouteGuards guards,
            MemberIdentityFactory memberIdentityFactory,
            QuizPracticalService practicalService) {
        this.attemptService = attemptService;
        this.accessService = accessService;
        this.questionService = questionService;
        this.guards = guards;
        this.memberIdentityFactory = memberIdentityFactory;
        this.practicalService = practicalService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(prefix + "/quiz/tests/{id}/start", this::startAttempt, StationPermission.USER, StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/tests/{id}/my-attempt", this::getMyAttempt, StationPermission.USER, StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/attempts/{id}/answer", this::saveAnswer, StationPermission.USER, StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/attempts/{id}/submit", this::submitAttempt, StationPermission.USER, StationModule.QUIZ);

        routes.get(
                prefix + "/quiz/tests/{id}/attempts",
                this::listAttempts,
                StationPermission.TEST_RESULT_READ,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/attempts/{id}",
                this::getAttemptDetail,
                StationPermission.TEST_RESULT_READ,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/attempts/{id}/reopen",
                this::reopenAttempt,
                StationPermission.TEST_MANAGER,
                StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/attempts/{id}", this::deleteAttempt, StationPermission.TEST_REVIEW, StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/answers/{id}/grade",
                this::gradeAnswer,
                StationPermission.TEST_REVIEW,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/attempts/{id}/grade",
                this::gradeAttempt,
                StationPermission.TEST_REVIEW,
                StationModule.QUIZ);
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/start",
            methods = HttpMethod.POST,
            queryParams =
                    @OpenApiParam(
                            name = "memberId",
                            type = Integer.class,
                            description = "A member in the reader's care to act for; the reader where left out"),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizAttemptDetail.class)),
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = QuizAttemptDetail.class))
            })
    private void startAttempt(Context ctx) {
        int testId = pathInt(ctx, "id");
        var session = StationSession.from(ctx);
        var test = guards.requireOwnedTest(ctx, testId);
        var acting = guards.requireActingMember(ctx, session);
        if (!accessService.isTestAccessible(test, acting.memberId(), acting.permissions())) {
            throw QuizRefusal.QUIZ_TEST_NOT_OPEN_TO_YOU.raise();
        }
        var existing = attemptService.findAttempt(testId, acting.memberId());
        if (existing.isPresent()) {
            ctx.json(detailFor(existing.get(), false, null));
            return;
        }
        var attempt = attemptService.startAttempt(testId, acting.memberId());
        ctx.status(HttpStatus.CREATED).json(detailFor(attempt, false, null));
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/my-attempt",
            methods = HttpMethod.GET,
            queryParams =
                    @OpenApiParam(
                            name = "memberId",
                            type = Integer.class,
                            description = "A member in the reader's care to act for; the reader where left out"),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MyQuizAttempt.class)))
    private void getMyAttempt(Context ctx) {
        int testId = pathInt(ctx, "id");
        var session = StationSession.from(ctx);
        guards.requireOwnedTest(ctx, testId);
        var attempt = attemptService.findAttempt(
                testId, guards.requireActingMember(ctx, session).memberId());
        if (attempt.isEmpty()) {
            ctx.json(new NoQuizAttempt());
            return;
        }
        ctx.json(detailFor(attempt.get(), false, null));
    }

    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}/answer",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizAnswerRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizSuccessResponse.class)))
    private void saveAnswer(Context ctx) {
        var session = StationSession.from(ctx);
        var attempt = guards.requireMemberAttempt(ctx, session);
        if (attempt.status() != AttemptStatus.IN_PROGRESS) {
            throw QuizRefusal.QUIZ_ALREADY_HANDED_IN.raise();
        }
        var req = ctx.bodyAsClass(QuizAnswerRequest.class);
        attemptService.saveAnswer(attempt.id(), req.questionId(), req.answer());
        ctx.json(new QuizSuccessResponse(true));
    }

    /**
     * Hands a paper in.
     *
     * <p>A paper that was not still being written is refused rather than answered as though it had
     * been taken. It used to answer with the attempt whatever happened, so somebody whose time had
     * run out, or whose paper was already in, was shown that it had gone through and had no reason to
     * look again.
     */
    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}/submit",
            methods = HttpMethod.POST,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizTestAttempt.class)))
    private void submitAttempt(Context ctx) {
        var session = StationSession.from(ctx);
        var attempt = guards.requireMemberAttempt(ctx, session);
        if (!practicalService.submit(attempt)) {
            throw QuizRefusal.QUIZ_NOT_HANDED_IN.raise();
        }
        ctx.json(attemptService
                .findAttemptById(attempt.id())
                .orElseThrow(QuizRefusal.QUIZ_ATTEMPT_NOT_HERE_AFTER_HANDING_IN::raise));
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/attempts",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizTestAttempt[].class)))
    private void listAttempts(Context ctx) {
        int testId = pathInt(ctx, "id");
        guards.requireOwnedTest(ctx, testId);
        ctx.json(attemptService.findAttempts(testId));
    }

    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizAttemptDetail.class)))
    private void getAttemptDetail(Context ctx) {
        int attemptId = pathInt(ctx, "id");
        var attempt = guards.requireOwnedAttempt(ctx, attemptId);
        MemberIdentity memberIdentity = null;
        try {
            memberIdentity = memberIdentityFactory.fromMemberId(attempt.memberId());
        } catch (Exception ignored) {
        }
        ctx.json(detailFor(attempt, true, memberIdentity));
    }

    /**
     * An attempt with its questions, its answers and the order it shows every question's answers in.
     *
     * @param withQuestions whether the questions go along in full, for a reviewer
     */
    private QuizAttemptDetail detailFor(
            QuizTestAttempt attempt, boolean withQuestions, @Nullable MemberIdentity memberIdentity) {
        var view = attemptService.view(attempt);
        return new QuizAttemptDetail(
                attempt,
                view.places(),
                withQuestions ? attemptService.findAnswers(attempt.id()) : attemptService.findOwnAnswers(attempt.id()),
                withQuestions ? view.questions() : null,
                memberIdentity,
                view.orders());
    }

    @OpenApi(
            path = "/api/v1/quiz/answers/{id}/grade",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizGradeRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizSuccessResponse.class)))
    private void gradeAnswer(Context ctx) {
        int answerId = pathInt(ctx, "id");
        var answer = attemptService.findAnswerById(answerId).orElseThrow(QuizRefusal.QUIZ_ANSWER_NOT_HERE::raise);
        guards.requireOwnedAttempt(ctx, answer.attemptId());
        var req = ctx.bodyAsClass(QuizGradeRequest.class);
        if (req.points() == null) throw QuizRefusal.QUIZ_GRADE_NEEDS_POINTS.raise();
        attemptService.gradeAnswer(answerId, req.points());
        ctx.json(new QuizSuccessResponse(true));
    }

    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}/grade",
            methods = HttpMethod.POST,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizTestAttempt.class)))
    private void gradeAttempt(Context ctx) {
        int attemptId = pathInt(ctx, "id");
        var session = StationSession.from(ctx);
        guards.requireOwnedAttempt(ctx, attemptId);
        attemptService.gradeAttempt(attemptId, session.member().id());
        attemptService.findAttemptById(attemptId).ifPresentOrElse(ctx::json, () -> {
            throw QuizRefusal.QUIZ_ATTEMPT_NOT_HERE_AFTER_GRADING.raise();
        });
    }

    /**
     * Opens a handed in attempt again, so its member can change the answers before handing it in anew. Only test
     * managers may, since a graded attempt shows its member the solutions and opening it again would let them be
     * used.
     */
    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}/reopen",
            methods = HttpMethod.POST,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizTestAttempt.class)))
    private void reopenAttempt(Context ctx) {
        int attemptId = pathInt(ctx, "id");
        guards.requireOwnedAttempt(ctx, attemptId);
        if (!attemptService.reopenAttempt(attemptId)) throw QuizRefusal.QUIZ_ATTEMPT_STILL_OPEN.raise();
        ctx.json(attemptService.findAttemptById(attemptId).orElseThrow(QuizRefusal.QUIZ_ATTEMPT_NOT_HERE::raise));
    }

    /** Removes an attempt with its answers, so its member starts the test from the beginning. */
    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}",
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void deleteAttempt(Context ctx) {
        int attemptId = pathInt(ctx, "id");
        guards.requireOwnedAttempt(ctx, attemptId);
        attemptService.deleteAttempt(attemptId);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    public record QuizAnswerRequest(int questionId, String answer) {}

    public record QuizGradeRequest(Double points) {}

    /**
     * What a member finds of their own paper: the paper, or nothing where they have not started one.
     */
    public sealed interface MyQuizAttempt permits QuizAttemptDetail, NoQuizAttempt {}

    /**
     * An attempt with its questions and answers.
     *
     * @param questionDetails the questions in full, sent only to a reviewer
     * @param memberIdentity  who wrote the paper, sent only to a reviewer and only where it resolves
     * @param orders          the order the attempt shows each question's answers in, the same on screen, in
     *                        the solution and on a printed sheet
     */
    public record QuizAttemptDetail(
            QuizTestAttempt attempt,
            List<QuizTestAttemptQuestion> questions,
            List<QuizTestAnswer> answers,
            @Nullable List<QuizQuestion> questionDetails,
            @Nullable MemberIdentity memberIdentity,
            List<QuizAttemptOrder.QuestionOrder> orders)
            implements MyQuizAttempt {}

    /** The answer for a member who has not started the paper yet. */
    public record NoQuizAttempt() implements MyQuizAttempt {}
}
