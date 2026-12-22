/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.quiz.service.QuizResultService;
import dev.chojo.ember.feature.quiz.service.QuizResultService.QuizResultDetail;
import dev.chojo.ember.feature.quiz.service.QuizResultService.QuizResultSummary;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.queryInt;

/**
 * The graded test results of a member, for the member and for their guardians. Only a login is needed, since a
 * guardian may hold no other right at the station; who may read a result is decided by whose it is.
 */
@Singleton
public class QuizResultRoutes implements Routes {
    private final QuizResultService resultService;

    @Inject
    public QuizResultRoutes(QuizResultService resultService) {
        this.resultService = resultService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/quiz/results", this::listResults, StationPermission.LOGIN, StationModule.QUIZ);
        routes.get(prefix + "/quiz/results/{attemptId}", this::getResult, StationPermission.LOGIN, StationModule.QUIZ);
    }

    @OpenApi(
            path = "/api/v1/quiz/results",
            methods = HttpMethod.GET,
            summary = "The graded test results of the reader, or of a member they look after, the latest first",
            queryParams = @OpenApiParam(name = "memberId", type = Integer.class),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizResultSummary[].class)))
    private void listResults(Context ctx) {
        var session = StationSession.from(ctx);
        Integer memberId = queryInt(ctx, "memberId", GeneralRefusal.NOT_HERE_OR_NOT_YOURS);
        ctx.json(resultService.results(
                session, memberId != null ? memberId : session.member().id()));
    }

    @OpenApi(
            path = "/api/v1/quiz/results/{attemptId}",
            methods = HttpMethod.GET,
            summary = "One graded test result with its questions, the answers given and the solutions",
            pathParams = @OpenApiParam(name = "attemptId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizResultDetail.class)))
    private void getResult(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(resultService.result(session.stationId(), session.user(), pathInt(ctx, "attemptId")));
    }
}
