/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.SessionUse;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.quiz.service.LiveQuizService;
import dev.chojo.ember.feature.quiz.service.LiveQuizSession;
import dev.chojo.ember.feature.quiz.service.LiveQuizSignals;
import dev.chojo.ember.feature.quiz.service.LiveQuizViews;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.util.QrCodes;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.http.sse.SseHandler;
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
import java.util.UUID;

import static dev.chojo.ember.api.RouteSupport.pathUuid;

/**
 * A live quiz as its host runs it: start it from a catalog of the station, show its code and QR code on the
 * projector with who joined, go on question by question, reveal a question early, follow it as server-sent events,
 * and end it. Any member allowed to host reaches every session of the station.
 */
@Singleton
public class LiveQuizRoutes implements Routes {
    private static final int QR_SIZE = 600;
    private static final int DEFAULT_SECONDS = 30;

    private final LiveQuizService live;
    private final LiveQuizViews views;
    private final LiveQuizSignals signals;
    private final QuizRouteGuards guards;
    private final Api apiConfig;

    @Inject
    public LiveQuizRoutes(
            LiveQuizService live, LiveQuizViews views, LiveQuizSignals signals, QuizRouteGuards guards, Api apiConfig) {
        this.live = live;
        this.views = views;
        this.signals = signals;
        this.guards = guards;
        this.apiConfig = apiConfig;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(prefix + "/quiz/live", this::start, StationPermission.QUIZ_LIVE_HOST, StationModule.QUIZ);
        routes.get(prefix + "/quiz/live/{id}", this::get, StationPermission.QUIZ_LIVE_HOST, StationModule.QUIZ);
        routes.get(prefix + "/quiz/live/{id}/qr", this::getQr, StationPermission.QUIZ_LIVE_HOST, StationModule.QUIZ);
        routes.delete(prefix + "/quiz/live/{id}", this::end, StationPermission.QUIZ_LIVE_HOST, StationModule.QUIZ);
        routes.post(prefix + "/quiz/live/{id}/next", this::goOn, StationPermission.QUIZ_LIVE_HOST, StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/live/{id}/reveal", this::reveal, StationPermission.QUIZ_LIVE_HOST, StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/live/{id}/events",
                this::events,
                StationPermission.QUIZ_LIVE_HOST,
                StationModule.QUIZ,
                SessionUse.PASSIVE);
    }

    @OpenApi(
            path = "/api/v1/quiz/live/{id}/next",
            methods = HttpMethod.POST,
            summary = "Open the next question of a live quiz, or end it with the final ranking after the last one",
            tags = {"Live Quiz"},
            pathParams = @OpenApiParam(name = "id", type = UUID.class, required = true),
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = LiveQuizViews.LiveQuizHostState.class)))
    private void goOn(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        var id = pathUuid(ctx, "id");
        live.goOn(stationId, id);
        ctx.json(views.host(live.hosted(stationId, id)));
    }

    @OpenApi(
            path = "/api/v1/quiz/live/{id}/reveal",
            methods = HttpMethod.POST,
            summary = "Close the open question of a live quiz before its time is up",
            tags = {"Live Quiz"},
            pathParams = @OpenApiParam(name = "id", type = UUID.class, required = true),
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = LiveQuizViews.LiveQuizHostState.class)))
    private void reveal(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        var id = pathUuid(ctx, "id");
        live.reveal(stationId, id);
        ctx.json(views.host(live.hosted(stationId, id)));
    }

    @OpenApi(
            path = "/api/v1/quiz/live/{id}/events",
            methods = HttpMethod.GET,
            summary = "Stream what the projector shows of a live quiz as server-sent events",
            description = "Sends `state` once open and on every change, `ping` every 20 seconds, and `ended` once the"
                    + " quiz is over.",
            tags = {"Live Quiz"},
            pathParams = @OpenApiParam(name = "id", type = UUID.class, required = true),
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content =
                                    @OpenApiContent(
                                            from = LiveQuizViews.LiveQuizHostState.class,
                                            type = "text/event-stream")))
    private void events(Context ctx) {
        var session = live.hosted(StationSession.from(ctx).stationId(), pathUuid(ctx, "id"));
        new SseHandler(0, client -> SseLiveQuizStream.attach(signals, session, null, client)).handle(ctx);
    }

    @OpenApi(
            path = "/api/v1/quiz/live",
            methods = HttpMethod.POST,
            summary = "Start a live quiz from a catalog of the station",
            tags = {"Live Quiz"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LiveQuizStartRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = LiveQuizHostView.class)))
    private void start(Context ctx) {
        var request = ctx.bodyAsClass(LiveQuizStartRequest.class);
        var catalog = guards.requireOwnedCatalog(ctx, request.catalogId());
        var categoryId = request.categoryId();
        if (categoryId != null) guards.requireOwnedCategory(ctx, categoryId);
        var seconds = request.secondsPerQuestion();
        var session = live.start(
                catalog,
                categoryId,
                request.questionIds(),
                seconds == null ? DEFAULT_SECONDS : seconds,
                Boolean.TRUE.equals(request.speedCounts()));
        ctx.status(HttpStatus.CREATED).json(viewOf(session));
    }

    @OpenApi(
            path = "/api/v1/quiz/live/{id}",
            methods = HttpMethod.GET,
            summary = "A running live quiz of the station with who joined",
            tags = {"Live Quiz"},
            pathParams = @OpenApiParam(name = "id", type = UUID.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LiveQuizHostView.class)))
    private void get(Context ctx) {
        ctx.json(viewOf(live.hosted(StationSession.from(ctx).stationId(), pathUuid(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/quiz/live/{id}/qr",
            methods = HttpMethod.GET,
            summary = "The QR code phones join a running live quiz with",
            tags = {"Live Quiz"},
            pathParams = @OpenApiParam(name = "id", type = UUID.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/png")))
    private void getQr(Context ctx) {
        var session = live.hosted(StationSession.from(ctx).stationId(), pathUuid(ctx, "id"));
        ctx.header("Cache-Control", "private, no-store");
        ctx.contentType("image/png");
        ctx.result(QrCodes.png(joinUrlOf(session), QR_SIZE));
    }

    @OpenApi(
            path = "/api/v1/quiz/live/{id}",
            methods = HttpMethod.DELETE,
            summary = "End a running live quiz",
            tags = {"Live Quiz"},
            pathParams = @OpenApiParam(name = "id", type = UUID.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void end(Context ctx) {
        live.end(StationSession.from(ctx).stationId(), pathUuid(ctx, "id"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    private LiveQuizHostView viewOf(LiveQuizSession session) {
        return new LiveQuizHostView(
                session.id(),
                session.code(),
                joinUrlOf(session),
                apiConfig.baseUrl() + "/live",
                session.title(),
                session.questionIds().size(),
                session.secondsPerQuestion(),
                session.speedCounts(),
                views.host(session));
    }

    private String joinUrlOf(LiveQuizSession session) {
        return apiConfig.baseUrl() + "/live/" + session.code();
    }

    /**
     * What a live quiz is started with.
     *
     * @param catalogId          the catalog its questions come from
     * @param categoryId         only this category, or null for all
     * @param questionIds        only these questions of the catalog, or null for all
     * @param secondsPerQuestion how long each question stays open, 30 when not given
     * @param speedCounts        whether answering fast earns more
     */
    public record LiveQuizStartRequest(
            int catalogId,
            @Nullable Integer categoryId,
            @Nullable List<Integer> questionIds,
            @Nullable Integer secondsPerQuestion,
            @Nullable Boolean speedCounts) {}

    /**
     * A running live quiz as its host sees it.
     *
     * @param id                 the id the projector reaches it by
     * @param code               the code phones join with
     * @param joinUrl            the address phones open to join, with the code in it, which the QR code holds
     * @param joinAddress        the address where the code is typed in, for whoever does not scan
     * @param title              the catalog's name
     * @param questionCount      how many questions it asks
     * @param secondsPerQuestion how long each question stays open
     * @param speedCounts        whether answering fast earns more
     * @param state              what the projector shows at this moment
     */
    public record LiveQuizHostView(
            UUID id,
            String code,
            String joinUrl,
            String joinAddress,
            String title,
            int questionCount,
            int secondsPerQuestion,
            boolean speedCounts,
            LiveQuizViews.LiveQuizHostState state) {}
}
