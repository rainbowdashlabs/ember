/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.quiz.service.QuizPaperSheetService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * Printed sheets of quiz tests.
 */
@Singleton
public class QuizPaperSheetRoutes implements Routes {
    private final QuizPaperSheetService sheetService;
    private final QuizRouteGuards guards;

    @Inject
    public QuizPaperSheetRoutes(QuizPaperSheetService sheetService, QuizRouteGuards guards) {
        this.sheetService = sheetService;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(
                prefix + "/quiz/tests/{id}/paper-sheets",
                this::printSheets,
                StationPermission.TEST_CONFIGURE,
                StationModule.QUIZ);
    }

    /**
     * Prints sheets of a test as one PDF: a number of blank sheets, or one for each person named.
     */
    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/paper-sheets",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = PrintSheetsRequest.class)),
            responses = @OpenApiResponse(status = "200"))
    private void printSheets(Context ctx) {
        var session = StationSession.from(ctx);
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(PrintSheetsRequest.class);
        var pdf = sheetService.print(
                test,
                request.countOrNone(),
                request.memberIdsOrNone(),
                session.member().id());
        ctx.contentType("application/pdf");
        ctx.header("Content-Disposition", pdf.contentDisposition());
        ctx.result(pdf.bytes());
    }

    /**
     * What to print.
     *
     * @param count     how many blank sheets, used when no person is named
     * @param memberIds the people to print one sheet each for
     */
    public record PrintSheetsRequest(
            @Nullable Integer count, @Nullable List<Integer> memberIds) {
        int countOrNone() {
            return count != null ? count : 0;
        }

        List<Integer> memberIdsOrNone() {
            return memberIds != null ? memberIds : List.of();
        }
    }
}
