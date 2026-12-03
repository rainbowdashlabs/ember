/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.FileResponse;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.route.FinanceDuesRoutes.FinanceDuesPaymentRequest;
import dev.chojo.ember.feature.finance.route.FinanceStatementRoutes.FinanceStatementConfirmRequest;
import dev.chojo.ember.feature.finance.service.FederatedFinanceGuards;
import dev.chojo.ember.feature.finance.service.FederatedFinanceRecordsService;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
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

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.pathUuid;

/**
 * The dues, bank statements and financial years of accounts partner stations share with this station, kept and read
 * from here. Open to every signed-in member at the route; the services hold dues and statements to those keeping
 * the account's books and the year to its readers, and the keeping station decides again.
 */
@Singleton
public class FederatedFinanceRecordsRoutes implements Routes {
    private static final String API = "/api/v1";
    private static final String ACCOUNT = "/federated/finance/{stationUid}/accounts/{accountUid}";
    private static final String ENTRY = ACCOUNT + "/dues/entries/{entryId}";
    private static final String STATEMENT = ACCOUNT + "/statements/{statementId}";
    private static final String YEAR = ACCOUNT + "/years/{year}";

    private final FederatedFinanceRecordsService records;
    private final FederatedFinanceGuards guards;

    @Inject
    public FederatedFinanceRecordsRoutes(FederatedFinanceRecordsService records, FederatedFinanceGuards guards) {
        this.records = records;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        var login = StationPermission.LOGIN;
        var module = StationModule.FINANCE;
        routes.get(prefix + ACCOUNT + "/dues/plans", this::duesPlans, login, module);
        routes.get(prefix + ACCOUNT + "/dues/plans/{planId}/entries", this::duesEntries, login, module);
        routes.get(prefix + ENTRY + "/payments", this::duesPayments, login, module);
        routes.post(prefix + ENTRY + "/payments", this::payDues, login, module);
        routes.delete(prefix + ENTRY + "/payments/{bookingId}", this::undoDues, login, module);
        routes.get(prefix + ACCOUNT + "/statements", this::statements, login, module);
        routes.post(prefix + ACCOUNT + "/statements", this::uploadStatement, login, module);
        routes.get(prefix + ACCOUNT + "/statement-format", this::statementFormat, login, module);
        routes.get(prefix + STATEMENT, this::statement, login, module);
        routes.post(prefix + STATEMENT + "/confirm", this::confirmStatement, login, module);
        routes.delete(prefix + STATEMENT, this::discardStatement, login, module);
        routes.get(prefix + ACCOUNT + "/documents", this::documents, login, module);
        routes.get(prefix + ACCOUNT + "/documents/{documentId}/file", this::documentFile, login, module);
        routes.get(prefix + YEAR, this::yearState, login, module);
        routes.get(prefix + YEAR + "/report", this::yearReport, login, module);
        routes.get(prefix + YEAR + "/archive", this::yearArchive, login, module);
    }

    @OpenApi(
            path = API + ACCOUNT + "/dues/plans",
            methods = HttpMethod.GET,
            summary = "The dues plans paid into a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesPlan[].class)))
    private void duesPlans(Context ctx) {
        ctx.json(records.duesPlans(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/dues/plans/{planId}/entries",
            methods = HttpMethod.GET,
            summary = "The dues owed under a plan of a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "planId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesEntry[].class)))
    private void duesEntries(Context ctx) {
        ctx.json(records.duesEntries(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), pathInt(ctx, "planId")));
    }

    @OpenApi(
            path = API + ENTRY + "/payments",
            methods = HttpMethod.GET,
            summary = "The payments of dues on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "entryId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesPayment[].class)))
    private void duesPayments(Context ctx) {
        ctx.json(records.duesPayments(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), entryOf(ctx)));
    }

    @OpenApi(
            path = API + ENTRY + "/payments",
            methods = HttpMethod.POST,
            summary = "Book a payment of dues on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "entryId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDuesPaymentRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceBooking.class)))
    private void payDues(Context ctx) {
        var request = ctx.bodyAsClass(FinanceDuesPaymentRequest.class);
        ctx.json(records.payDues(
                StationSession.from(ctx),
                stationOf(ctx),
                accountOf(ctx),
                entryOf(ctx),
                request.paidOn(),
                request.amountCents(),
                request.purpose()));
    }

    @OpenApi(
            path = API + ENTRY + "/payments/{bookingId}",
            methods = HttpMethod.DELETE,
            summary = "Undo a payment of dues on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "entryId", type = Integer.class, required = true),
                @OpenApiParam(name = "bookingId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void undoDues(Context ctx) {
        records.undoDues(
                StationSession.from(ctx), stationOf(ctx), accountOf(ctx), entryOf(ctx), pathInt(ctx, "bookingId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = API + ACCOUNT + "/statements",
            methods = HttpMethod.GET,
            summary = "The statements of a shared account still waiting for review",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceStatement[].class)))
    private void statements(Context ctx) {
        ctx.json(records.statements(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/statements",
            methods = HttpMethod.POST,
            summary = "Read a statement file for a shared account at the station keeping it",
            description = "Multipart: file (CAMT.053 or CSV, at most 10 MB across stations), preset, mapping and"
                    + " detect as for the station's own accounts.",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceStatementView.class)))
    private void uploadStatement(Context ctx) {
        ctx.status(HttpStatus.CREATED)
                .json(records.uploadStatement(
                        StationSession.from(ctx),
                        stationOf(ctx),
                        accountOf(ctx),
                        ctx.uploadedFile("file"),
                        ctx.formParam("preset"),
                        ctx.formParam("mapping"),
                        Boolean.parseBoolean(ctx.formParam("detect"))));
    }

    @OpenApi(
            path = API + ACCOUNT + "/statement-format",
            methods = HttpMethod.GET,
            summary = "How the CSV statements of a shared account are read",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = FinanceStatementService.FinanceCsvFormat.class)))
    private void statementFormat(Context ctx) {
        ctx.json(records.statementFormat(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + STATEMENT,
            methods = HttpMethod.GET,
            summary = "A statement of a shared account with its lines",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "statementId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceStatementView.class)))
    private void statement(Context ctx) {
        ctx.json(records.statement(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), statementOf(ctx)));
    }

    @OpenApi(
            path = API + STATEMENT + "/confirm",
            methods = HttpMethod.POST,
            summary = "Confirm lines of a statement of a shared account, all together or none",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "statementId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceStatementConfirmRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceStatementView.class)))
    private void confirmStatement(Context ctx) {
        var request = ctx.bodyAsClass(FinanceStatementConfirmRequest.class);
        ctx.json(records.confirmStatement(
                StationSession.from(ctx),
                stationOf(ctx),
                accountOf(ctx),
                statementOf(ctx),
                Objects.requireNonNullElse(request.decisions(), List.of())));
    }

    @OpenApi(
            path = API + STATEMENT,
            methods = HttpMethod.DELETE,
            summary = "Throw away a statement of a shared account none of whose lines is confirmed",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "statementId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void discardStatement(Context ctx) {
        records.discardStatement(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), statementOf(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = API + ACCOUNT + "/documents",
            methods = HttpMethod.GET,
            summary = "The invoices and donation receipts the keeping station issued on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDocument[].class)))
    private void documents(Context ctx) {
        ctx.json(records.documents(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/documents/{documentId}/file",
            methods = HttpMethod.GET,
            summary = "The PDF of a document issued on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "documentId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/pdf")))
    private void documentFile(Context ctx) {
        var file = records.documentFile(
                StationSession.from(ctx), stationOf(ctx), accountOf(ctx), pathInt(ctx, "documentId"));
        FileResponse.send(ctx, file.mimeType(), file.fileName(), file.data());
    }

    @OpenApi(
            path = API + YEAR,
            methods = HttpMethod.GET,
            summary = "Where a financial year of a shared account stands with its close",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "year", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceYearState.class)))
    private void yearState(Context ctx) {
        ctx.json(records.yearState(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), yearOf(ctx)));
    }

    @OpenApi(
            path = API + YEAR + "/report",
            methods = HttpMethod.GET,
            summary = "The year report of a shared account as a PDF",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "year", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/pdf")))
    private void yearReport(Context ctx) {
        sendYearFile(ctx, false);
    }

    @OpenApi(
            path = API + YEAR + "/archive",
            methods = HttpMethod.GET,
            summary = "The year report of a shared account with everything behind it, as a ZIP",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "year", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/zip")))
    private void yearArchive(Context ctx) {
        sendYearFile(ctx, true);
    }

    private void sendYearFile(Context ctx, boolean archive) {
        var file = records.yearFile(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), yearOf(ctx), archive);
        FileResponse.send(ctx, file.mimeType(), file.fileName(), file.data());
    }

    private UUID stationOf(Context ctx) {
        return guards.requireSharingStation(StationSession.from(ctx), pathUuid(ctx, "stationUid"));
    }

    private static UUID accountOf(Context ctx) {
        return pathUuid(ctx, "accountUid");
    }

    private static int entryOf(Context ctx) {
        return pathInt(ctx, "entryId");
    }

    private static int statementOf(Context ctx) {
        return pathInt(ctx, "statementId");
    }

    private static int yearOf(Context ctx) {
        return pathInt(ctx, "year");
    }
}
