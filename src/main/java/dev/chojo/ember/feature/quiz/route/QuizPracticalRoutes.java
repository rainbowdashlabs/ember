/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.quiz.entity.RunAttempt;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService.CombinedResult;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService.PracticalNote;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * The practical part of quiz tests: the protocol run a test names, where a person goes for it, and the
 * result over both parts.
 */
@Singleton
public class QuizPracticalRoutes implements Routes {
    private final QuizPracticalService practicalService;
    private final QuizRouteGuards guards;

    @Inject
    public QuizPracticalRoutes(QuizPracticalService practicalService, QuizRouteGuards guards) {
        this.practicalService = practicalService;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/quiz/tests/{id}/practical",
                this::getPractical,
                StationPermission.TEST_CONFIGURE,
                StationModule.QUIZ);
        routes.put(
                prefix + "/quiz/tests/{id}/practical",
                this::setPractical,
                StationPermission.TEST_CONFIGURE,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/practical/runs", this::listRuns, StationPermission.TEST_CONFIGURE, StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/practical/templates",
                this::listTemplates,
                StationPermission.TEST_CONFIGURE,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/tests/{id}/practical-note", this::getNote, StationPermission.USER, StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/attempts/{id}/practical",
                this::getResult,
                StationPermission.TEST_RESULT_READ,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/attempts/{id}/practical",
                this::takeOver,
                StationPermission.TEST_REVIEW,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/tests/{id}/practical-results",
                this::getResults,
                StationPermission.TEST_RESULT_READ,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/runs/{id}/attempts",
                this::attemptsOfRun,
                StationPermission.TEST_RESULT_READ,
                StationModule.QUIZ);
        routes.put(
                prefix + "/quiz/tests/{id}/practical-exemptions/{memberId}",
                ctx -> setExemption(ctx, true),
                StationPermission.TEST_MANAGER,
                StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/tests/{id}/practical-exemptions/{memberId}",
                ctx -> setExemption(ctx, false),
                StationPermission.TEST_MANAGER,
                StationModule.QUIZ);
    }

    /** Waives the test's practical part for a member of its station, or asks it again. */
    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/practical-exemptions/{memberId}",
            methods = {HttpMethod.PUT, HttpMethod.DELETE},
            responses = @OpenApiResponse(status = "204"))
    private void setExemption(Context ctx, boolean exempt) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        practicalService.setExemption(test, pathInt(ctx, "memberId"), exempt);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /** The protocols a test can take its practical part from, by name. */
    @OpenApi(
            path = "/api/v1/quiz/practical/templates",
            methods = HttpMethod.GET,
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = QuizPracticalService.PracticalTemplate[].class)))
    private void listTemplates(Context ctx) {
        ctx.json(practicalService.templates(StationSession.from(ctx).stationId()));
    }

    /** The run a test names as its practical part, its threshold, and how many attempts count an entry of it. */
    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/practical",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = PracticalSettings.class)))
    private void getPractical(Context ctx) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        var practical = practicalService.practicalOf(test.id());
        ctx.json(new PracticalSettings(
                practical.runId(),
                practicalService.runOf(practical).orElse(null),
                practical.passThreshold(),
                practicalService.linkedAttempts(test.id())));
    }

    /**
     * Sets the protocol the test's practical part follows, starting the test's own run for a new one, or none, and
     * answers how many attempts let go of their run entry.
     */
    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/practical",
            methods = HttpMethod.PUT,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = PracticalRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = PracticalSettings.class)))
    private void setPractical(Context ctx) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(PracticalRequest.class);
        int released = practicalService.setPractical(
                test,
                request.protocolId(),
                request.passThreshold(),
                StationSession.from(ctx).member().id());
        var practical = practicalService.practicalOf(test.id());
        ctx.json(new PracticalSettings(
                practical.runId(),
                practicalService.runOf(practical).orElse(null),
                practical.passThreshold(),
                released));
    }

    /** Where the person asking goes for the test's practical part; nothing for a test without one. */
    /** The open runs of the station that a test can name as its practical part. */
    @OpenApi(
            path = "/api/v1/quiz/practical/runs",
            methods = HttpMethod.GET,
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = QuizPracticalService.PracticalRun[].class)))
    private void listRuns(Context ctx) {
        ctx.json(practicalService.openRuns(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/practical-note",
            methods = HttpMethod.GET,
            queryParams =
                    @OpenApiParam(
                            name = "memberId",
                            type = Integer.class,
                            description = "A member in the reader's care to act for; the reader where left out"),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = PracticalNote.class)),
                @OpenApiResponse(status = "204")
            })
    private void getNote(Context ctx) {
        var session = StationSession.from(ctx);
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        practicalService
                .noteFor(test, guards.requireActingMember(ctx, session).memberId())
                .ifPresentOrElse(ctx::json, () -> ctx.status(HttpStatus.NO_CONTENT));
    }

    /** Every attempt's result over theory and practice, by attempt id, for a test's attempt list. */
    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/practical-results",
            methods = HttpMethod.GET,
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = QuizPracticalService.AttemptResult[].class)))
    private void getResults(Context ctx) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        ctx.json(practicalService.attemptResults(test.id()));
    }

    /** The attempt's result over theory and practice. */
    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}/practical",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CombinedResult.class)))
    private void getResult(Context ctx) {
        ctx.json(practicalService.resultOf(guards.requireOwnedAttempt(ctx, pathInt(ctx, "id"))));
    }

    /** Counts a run entry of the person into the attempt. */
    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}/practical",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = TakeOverRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void takeOver(Context ctx) {
        var attempt = guards.requireOwnedAttempt(ctx, pathInt(ctx, "id"));
        practicalService.takeOver(
                attempt, ctx.bodyAsClass(TakeOverRequest.class).runMemberId());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /** The attempts that count entries of a protocol run, for the run's member list. */
    @OpenApi(
            path = "/api/v1/quiz/runs/{id}/attempts",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = RunAttempt[].class)))
    private void attemptsOfRun(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(practicalService.attemptsOfRun(session.stationId(), pathInt(ctx, "id")));
    }

    /**
     * The practical part of a test.
     *
     * @param runId          the run, null for none
     * @param run            the run described, open or closed since; null for none or a run deleted since
     * @param passThreshold  percent of both parts together needed to pass, null for none
     * @param linkedAttempts how many attempts count an entry of the run; after a change, how many let go
     */
    public record PracticalSettings(
            @Nullable Integer runId,
            QuizPracticalService.@Nullable PracticalRun run,
            @Nullable Integer passThreshold,
            int linkedAttempts) {}

    /**
     * The protocol the practical part follows and the threshold over both parts.
     *
     * @param protocolId    the protocol, whose run the test starts for itself, or {@code null} for no practical part
     * @param passThreshold percent of both parts together needed to pass, or {@code null} for none
     */
    public record PracticalRequest(
            @Nullable Integer protocolId, @Nullable Integer passThreshold) {}

    /** The run entry to count into an attempt. */
    public record TakeOverRequest(int runMemberId) {}
}
