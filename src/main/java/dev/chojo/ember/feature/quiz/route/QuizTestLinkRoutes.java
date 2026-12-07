/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizTestLinkService;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.util.QrCodes;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * The link a quiz test is taken by without a login, as the people running the test handle it: show it with its
 * QR code, renew it, switch it off, and free an attempt from the phone it runs on. Also the background count of an
 * attempt written while logged in.
 */
@Singleton
public class QuizTestLinkRoutes implements Routes {
    private static final int QR_SIZE = 600;

    private final QuizTestLinkService links;
    private final QuizRouteGuards guards;
    private final Api apiConfig;

    @Inject
    public QuizTestLinkRoutes(QuizTestLinkService links, QuizRouteGuards guards, Api apiConfig) {
        this.links = links;
        this.guards = guards;
        this.apiConfig = apiConfig;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/quiz/tests/{id}/link", this::getLink, StationPermission.TEST_CONFIGURE, StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/tests/{id}/link",
                this::renewLink,
                StationPermission.TEST_CONFIGURE,
                StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/tests/{id}/link",
                this::removeLink,
                StationPermission.TEST_CONFIGURE,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/tests/{id}/link/qr", this::getQr, StationPermission.TEST_CONFIGURE, StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/tests/{id}/link/attempts/{memberId}",
                this::release,
                StationPermission.TEST_CONFIGURE,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/attempts/{id}/background",
                this::countBackground,
                StationPermission.USER,
                StationModule.QUIZ);
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/link",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizTestLink.class)))
    private void getLink(Context ctx) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        ctx.json(new QuizTestLink(links.linkOf(test.id()).map(this::urlOf).orElse(null)));
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/link",
            methods = HttpMethod.POST,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizTestLink.class)))
    private void renewLink(Context ctx) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        ctx.json(new QuizTestLink(urlOf(links.renewLink(test.id()))));
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/link",
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void removeLink(Context ctx) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        links.removeLink(test.id());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/link/qr",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/png")))
    private void getQr(Context ctx) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        var token = links.linkOf(test.id()).orElseThrow(QuizRefusal.QUIZ_LINK_NOT_HERE::raise);
        ctx.header("Cache-Control", "private, no-store");
        ctx.contentType("image/png");
        ctx.result(QrCodes.png(urlOf(token), QR_SIZE));
    }

    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/link/attempts/{memberId}",
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void release(Context ctx) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        links.release(test.id(), pathInt(ctx, "memberId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/quiz/attempts/{id}/background",
            methods = HttpMethod.POST,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizSuccessResponse.class)))
    private void countBackground(Context ctx) {
        var attempt = guards.requireMemberAttempt(ctx, StationSession.from(ctx));
        ctx.json(new QuizSuccessResponse(links.countBackground(attempt.id())));
    }

    private String urlOf(String token) {
        return apiConfig.baseUrl() + "/q/" + token;
    }

    /**
     * The link a test is taken by without a login.
     *
     * @param url the address, or null while the test has no link
     */
    public record QuizTestLink(@Nullable String url) {}
}
