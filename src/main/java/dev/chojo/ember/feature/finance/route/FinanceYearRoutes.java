/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceClosedYear;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceHolderReportService;
import dev.chojo.ember.feature.finance.service.FinanceYearReportService;
import dev.chojo.ember.feature.finance.service.FinanceYearService;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.util.ExportedDocument;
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
import static dev.chojo.ember.api.RouteSupport.queryInt;

/**
 * The financial years of an account: where a year stands with its close, closing it, reopening it, and the year
 * report for the cash auditors as a PDF and as a ZIP with everything behind it; and the year report of a holder over
 * every account and fund it holds.
 *
 * <p>Reading a year and its report needs reading the account; closing needs keeping its books, which the
 * service decides. A holder's report needs reading every account and fund it holds, which the service decides as
 * well. Listing the closed years and reopening one need the right to set up the finances and answer
 * nothing of the account's money.
 */
@Singleton
public class FinanceYearRoutes implements Routes {
    private static final String YEAR_PATH = "/finance/accounts/{id}/years/{year}";

    private final FinanceYearService years;
    private final FinanceYearReportService reports;
    private final FinanceBookingGuards guards;
    private final FinanceHolderReportService holderReports;

    @Inject
    public FinanceYearRoutes(
            FinanceYearService years,
            FinanceYearReportService reports,
            FinanceBookingGuards guards,
            FinanceHolderReportService holderReports) {
        this.years = years;
        this.reports = reports;
        this.guards = guards;
        this.holderReports = holderReports;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + YEAR_PATH, this::state, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(prefix + YEAR_PATH + "/close", this::close, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/finance/accounts/{id}/closed-years",
                this::closedYears,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.post(
                prefix + YEAR_PATH + "/reopen", this::reopen, StationPermission.FINANCE_MANAGER, StationModule.FINANCE);
        routes.get(prefix + YEAR_PATH + "/report", this::report, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(prefix + YEAR_PATH + "/archive", this::archive, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/finance/holder-reports",
                this::reportableHolders,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/holders/{id}/year/{year}/report",
                this::holderReport,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/years/{year}",
            methods = HttpMethod.GET,
            summary = "Where a financial year of an account stands with its close",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "year", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceYearState.class)))
    private void state(Context ctx) {
        var session = StationSession.from(ctx);
        var account = guards.requireAccount(session, pathInt(ctx, "id"));
        ctx.json(years.state(account, pathInt(ctx, "year")));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/years/{year}/close",
            methods = HttpMethod.POST,
            summary = "Close a financial year of an account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "year", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CloseYearRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceYearState.class)))
    private void close(Context ctx) {
        var session = StationSession.from(ctx);
        var account = guards.requireAccount(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(CloseYearRequest.class);
        ctx.json(years.close(session, account, pathInt(ctx, "year"), request.countedCents()));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/closed-years",
            methods = HttpMethod.GET,
            summary = "The closed financial years of an account, for reopening one, without any of its money",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceClosedYear[].class)))
    private void closedYears(Context ctx) {
        var session = StationSession.from(ctx);
        var account = years.requireManaged(session.stationId(), pathInt(ctx, "id"));
        ctx.json(years.closedYears(account));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/years/{year}/reopen",
            methods = HttpMethod.POST,
            summary = "Open a closed financial year of an account again",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "year", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ReopenYearRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void reopen(Context ctx) {
        var session = StationSession.from(ctx);
        var account = years.requireManaged(session.stationId(), pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(ReopenYearRequest.class);
        years.reopen(session, account, pathInt(ctx, "year"), request.reason());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/years/{year}/report",
            methods = HttpMethod.GET,
            summary = "The year report of an account as a PDF",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "year", type = Integer.class, required = true)
            },
            queryParams = @OpenApiParam(name = "fundId", type = Integer.class, description = "One fund of the account"),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/pdf")))
    private void report(Context ctx) {
        var session = StationSession.from(ctx);
        var account = guards.requireAccount(session, pathInt(ctx, "id"), fundOf(ctx));
        send(ctx, "application/pdf", reports.report(session, account, pathInt(ctx, "year"), nameOf(session)));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/years/{year}/archive",
            methods = HttpMethod.GET,
            summary = "The year report of an account with its bookings as CSV and the paid invoices, as a ZIP",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "year", type = Integer.class, required = true)
            },
            queryParams = @OpenApiParam(name = "fundId", type = Integer.class, description = "One fund of the account"),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/zip")))
    private void archive(Context ctx) {
        var session = StationSession.from(ctx);
        var account = guards.requireAccount(session, pathInt(ctx, "id"), fundOf(ctx));
        send(ctx, "application/zip", reports.archive(session, account, pathInt(ctx, "year"), nameOf(session)));
    }

    @OpenApi(
            path = "/api/v1/finance/holder-reports",
            methods = HttpMethod.GET,
            summary = "The holders whose year report the caller may draw, as they read every account and fund it holds",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = FinanceHolderReportService.ReportableHolder[].class)))
    private void reportableHolders(Context ctx) {
        ctx.json(holderReports.reportable(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/holders/{id}/year/{year}/report",
            methods = HttpMethod.GET,
            summary = "The year report of a holder over every account and fund it holds, as a PDF",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "year", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/pdf")))
    private void holderReport(Context ctx) {
        var session = StationSession.from(ctx);
        send(
                ctx,
                "application/pdf",
                holderReports.report(session, pathInt(ctx, "id"), pathInt(ctx, "year"), nameOf(session)));
    }

    private static @Nullable Integer fundOf(Context ctx) {
        return queryInt(ctx, "fundId", FinanceRefusal.FUND_NOT_HERE);
    }

    private static void send(Context ctx, String type, ExportedDocument document) {
        ctx.contentType(type);
        ctx.header("Content-Disposition", document.contentDisposition());
        ctx.result(document.bytes());
    }

    private static String nameOf(StationSession session) {
        return NameParts.of(session.user().account()).official();
    }

    /**
     * Closing a financial year.
     *
     * @param countedCents the balance at the year's end as the statement or the cash box shows it, in euro cents
     */
    public record CloseYearRequest(@Nullable Long countedCents) {}

    /**
     * Reopening a closed financial year.
     *
     * @param reason why the year is reopened
     */
    public record ReopenYearRequest(@Nullable String reason) {}
}
