/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.quiz.entity.QuizPaperSheet;
import dev.chojo.ember.feature.quiz.service.PaperEntry;
import dev.chojo.ember.feature.quiz.service.QuizPaperEntryService;
import dev.chojo.ember.feature.quiz.service.QuizPaperSheetService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * Printed sheets of quiz tests.
 */
@Singleton
public class QuizPaperSheetRoutes implements Routes {
    private final QuizPaperSheetService sheetService;
    private final QuizPaperEntryService entryService;
    private final QuizRouteGuards guards;

    @Inject
    public QuizPaperSheetRoutes(
            QuizPaperSheetService sheetService, QuizPaperEntryService entryService, QuizRouteGuards guards) {
        this.sheetService = sheetService;
        this.entryService = entryService;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(
                prefix + "/quiz/tests/{id}/paper-sheets",
                this::printSheets,
                StationPermission.TEST_CONFIGURE,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/tests/{id}/paper-sheets",
                this::listSheets,
                StationPermission.TEST_REVIEW,
                StationModule.QUIZ);
        routes.get(prefix + "/quiz/paper/{code}", this::getSheet, StationPermission.TEST_REVIEW, StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/paper/{code}/entry",
                this::enterSheet,
                StationPermission.TEST_REVIEW,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/paper/{code}/void",
                this::voidSheet,
                StationPermission.TEST_CONFIGURE,
                StationModule.QUIZ);
    }

    /** The sheets printed of a test, newest last, for its sheet list. */
    @OpenApi(
            path = "/api/v1/quiz/tests/{id}/paper-sheets",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = PaperSheetSummary[].class)))
    private void listSheets(Context ctx) {
        var test = guards.requireOwnedTest(ctx, pathInt(ctx, "id"));
        ctx.json(entryService.sheetsOf(test.id()).stream()
                .map(PaperSheetSummary::of)
                .toList());
    }

    /** A sheet as printed, with its answer key, for entering what was written on it. */
    @OpenApi(
            path = "/api/v1/quiz/paper/{code}",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = PaperEntry.class)))
    private void getSheet(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(entryService.entry(entryService.requireSheet(session.stationId(), ctx.pathParam("code"))));
    }

    /** Keeps what was written on a sheet as a graded attempt and answers with its id. */
    @OpenApi(
            path = "/api/v1/quiz/paper/{code}/entry",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = PaperEntry.Request.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = EnteredSheet.class)))
    private void enterSheet(Context ctx) {
        var session = StationSession.from(ctx);
        var sheet = entryService.requireSheet(session.stationId(), ctx.pathParam("code"));
        int attemptId = entryService.enter(sheet, ctx.bodyAsClass(PaperEntry.Request.class));
        ctx.status(HttpStatus.CREATED).json(new EnteredSheet(attemptId));
    }

    /** Voids a sheet that was not entered. */
    @OpenApi(
            path = "/api/v1/quiz/paper/{code}/void",
            methods = HttpMethod.POST,
            responses = @OpenApiResponse(status = "204"))
    private void voidSheet(Context ctx) {
        var session = StationSession.from(ctx);
        entryService.voidSheet(entryService.requireSheet(session.stationId(), ctx.pathParam("code")));
        ctx.status(HttpStatus.NO_CONTENT);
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
     * A printed sheet in a test's sheet list.
     *
     * @param code      its code
     * @param memberId  the person it was printed for, null for a blank sheet
     * @param printedAt when it was printed
     * @param attemptId the attempt its answers were entered as, null until then
     * @param voided    whether it was voided
     */
    public record PaperSheetSummary(
            String code,
            @Nullable Integer memberId,
            Instant printedAt,
            @Nullable Integer attemptId,
            boolean voided) {
        static PaperSheetSummary of(QuizPaperSheet sheet) {
            return new PaperSheetSummary(
                    sheet.code(), sheet.memberId(), sheet.printedAt(), sheet.attemptId(), sheet.voidedAt() != null);
        }
    }

    /** The attempt a sheet's answers were kept as. */
    public record EnteredSheet(int attemptId) {}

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
