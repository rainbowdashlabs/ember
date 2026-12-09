/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.quiz.service.QuizAiGradingService;
import dev.chojo.ember.feature.quiz.service.QuizAiGradingService.GradePollResponse;
import dev.chojo.ember.feature.quiz.service.QuizAiGradingService.GradeRequest;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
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

import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * Proposals of points for the free answers of tests, made by the AI for the people who review the tests, and the
 * sample answers a proposal shows to be missing.
 */
@SuppressWarnings("DefaultAnnotationParam")
@Singleton
public class QuizAiGradingRoutes implements Routes {
    private final QuizAiGradingService gradingService;
    private final QuizQuestionService questionService;
    private final QuizRouteGuards guards;

    @Inject
    public QuizAiGradingRoutes(
            QuizAiGradingService gradingService, QuizQuestionService questionService, QuizRouteGuards guards) {
        this.gradingService = gradingService;
        this.questionService = questionService;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(
                prefix + "/quiz/attempts/{id}/ai-grade",
                this::gradeAttempt,
                StationPermission.TEST_REVIEW,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/tests/{id}/ai-grade",
                this::gradeTest,
                StationPermission.TEST_REVIEW,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/ai-grade/{jobId}",
                this::pollGrading,
                StationPermission.TEST_REVIEW,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/questions/{id}/sample-answers",
                this::addSampleAnswer,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
    }

    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}/ai-grade",
            methods = HttpMethod.POST,
            summary = "Start proposing points for the open free answers of an attempt",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GradeRequest.class)),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = AiRoutes.JobIdResponse.class)))
    private void gradeAttempt(Context ctx) {
        var session = StationSession.from(ctx);
        var attempt = guards.requireOwnedAttempt(ctx, pathInt(ctx, "id"));
        ctx.json(new AiRoutes.JobIdResponse(
                gradingService.startForAttempt(session.stationId(), session.accountId(), attempt, requestOf(ctx))));
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/ai-grade",
            methods = HttpMethod.POST,
            summary = "Start proposing points for the open free answers of every attempt of a test",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GradeRequest.class)),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = AiRoutes.JobIdResponse.class)))
    private void gradeTest(Context ctx) {
        var session = StationSession.from(ctx);
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        ctx.json(new AiRoutes.JobIdResponse(
                gradingService.startForTest(session.stationId(), session.accountId(), test.id(), requestOf(ctx))));
    }

    @OpenApi(
            path = "/api/v1/quiz/ai-grade/{jobId}",
            methods = HttpMethod.GET,
            summary = "Collect the proposed points since the last poll",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "jobId", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = GradePollResponse.class)))
    private void pollGrading(Context ctx) {
        ctx.json(gradingService.poll(StationSession.from(ctx).stationId(), ctx.pathParam("jobId")));
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}/sample-answers",
            methods = HttpMethod.POST,
            summary =
                    "Take an answer found right into what a free answer, an enumeration or one gap of a gap text accepts",
            tags = {"Quiz"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SampleAnswerRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void addSampleAnswer(Context ctx) {
        var question = guards.requireOwnedQuestion(ctx, pathInt(ctx, "id"));
        var req = ctx.bodyAsClass(SampleAnswerRequest.class);
        questionService.takeIntoSolution(question, Objects.requireNonNullElse(req.answer(), ""), req.gapIndex());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    private static GradeRequest requestOf(Context ctx) {
        return ctx.body().isBlank() ? new GradeRequest(null, null) : ctx.bodyAsClass(GradeRequest.class);
    }

    /**
     * @param answer   the answer to add, as a person corrected it
     * @param gapIndex the gap the answer belongs to, for a gap text only
     */
    public record SampleAnswerRequest(
            @Nullable String answer, @Nullable Integer gapIndex) {}
}
