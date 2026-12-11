/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceStatementGuards;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import dev.chojo.ember.feature.finance.service.FinanceStatementService.FinanceCsvFormat;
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
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.queryInt;

/**
 * Bank statements read for an account: uploading a file, reviewing its lines with what each most likely is, and
 * confirming them. Open to every signed-in member at the route; only the bookkeepers of the account get further,
 * which {@link FinanceStatementGuards} and the service decide.
 */
@Singleton
public class FinanceStatementRoutes implements Routes {
    private final FinanceStatementService statements;
    private final FinanceStatementGuards guards;
    private final FinanceBookingGuards accounts;
    private final FinanceAccessService access;

    @Inject
    public FinanceStatementRoutes(
            FinanceStatementService statements,
            FinanceStatementGuards guards,
            FinanceBookingGuards accounts,
            FinanceAccessService access) {
        this.statements = statements;
        this.guards = guards;
        this.accounts = accounts;
        this.access = access;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/finance/accounts/{id}/statements",
                this::list,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.post(
                prefix + "/finance/accounts/{id}/statements",
                this::upload,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/accounts/{id}/statement-format",
                this::format,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(prefix + "/finance/statements/{id}", this::get, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                prefix + "/finance/statements/{id}/confirm",
                this::confirm,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/statements/{id}", this::discard, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                prefix + "/finance/statements/{id}/lines/{lineId}/unmatch",
                this::unmatch,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/statements",
            methods = HttpMethod.GET,
            summary = "The statements of an account still waiting for review, or a page of the done ones",
            description = "Without done, every statement still under review, the newest first. With done=true, the"
                    + " statements whose lines are all confirmed, the latest done first, limit (1 to 50, 10 when left"
                    + " out) at a time after offset.",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(name = "done", type = Boolean.class),
                @OpenApiParam(name = "limit", type = Integer.class),
                @OpenApiParam(name = "offset", type = Integer.class)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceStatement[].class)))
    private void list(Context ctx) {
        var session = StationSession.from(ctx);
        var account = accounts.requireAccount(session, pathInt(ctx, "id"));
        if (!Boolean.parseBoolean(ctx.queryParam("done"))) {
            ctx.json(statements.open(account));
            return;
        }
        Integer limit = queryInt(ctx, "limit", GeneralRefusal.DOES_NOT_FIT);
        Integer offset = queryInt(ctx, "offset", GeneralRefusal.DOES_NOT_FIT);
        ctx.json(statements.done(
                account, limit == null ? FinanceStatementService.DONE_PAGE : limit, offset == null ? 0 : offset));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/statements",
            methods = HttpMethod.POST,
            summary = "Read a statement file for an account; nothing is booked until its lines are confirmed",
            description = "Multipart: file (CAMT.053 or CSV), preset (a bank layout for CSV, optional), mapping (the"
                    + " columns of a CSV file as JSON, optional), detect (true to find the bank layout afresh,"
                    + " optional). Without any, a CSV file is read by the layout kept for the account or by the first"
                    + " bank layout whose columns it has.",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceStatementView.class)))
    private void upload(Context ctx) {
        var session = StationSession.from(ctx);
        var account = accounts.requireAccount(session, pathInt(ctx, "id"));
        ctx.status(HttpStatus.CREATED)
                .json(statements.upload(
                        access.actorOf(session),
                        account,
                        FinanceStatementService.requestFile(ctx.uploadedFile("file")),
                        ctx.formParam("preset"),
                        ctx.formParam("mapping"),
                        Boolean.parseBoolean(ctx.formParam("detect"))));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/statement-format",
            methods = HttpMethod.GET,
            summary = "How the CSV statements of an account are read",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceCsvFormat.class)))
    private void format(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(statements.format(accounts.requireAccount(session, pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/statements/{id}",
            methods = HttpMethod.GET,
            summary = "A statement with its lines, each open one with what it most likely is",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceStatementView.class)))
    private void get(Context ctx) {
        var session = StationSession.from(ctx);
        var actor = access.actorOf(session);
        var statement = guards.requireStatement(actor, pathInt(ctx, "id"));
        ctx.json(statements.view(actor, statement));
    }

    @OpenApi(
            path = "/api/v1/finance/statements/{id}/confirm",
            methods = HttpMethod.POST,
            summary = "Book, match, pay with or leave out lines of a statement, all of them together",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceStatementConfirmRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceStatementView.class)))
    private void confirm(Context ctx) {
        var session = StationSession.from(ctx);
        var actor = access.actorOf(session);
        var statement = guards.requireStatement(actor, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceStatementConfirmRequest.class);
        ctx.json(statements.confirm(actor, statement, Objects.requireNonNullElse(request.decisions(), List.of())));
    }

    @OpenApi(
            path = "/api/v1/finance/statements/{id}",
            methods = HttpMethod.DELETE,
            summary = "Throw away a statement none of whose lines is confirmed",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void discard(Context ctx) {
        var session = StationSession.from(ctx);
        statements.discard(guards.requireStatement(session, pathInt(ctx, "id")), ChangeActor.of(session));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/statements/{id}/lines/{lineId}/unmatch",
            methods = HttpMethod.POST,
            summary = "Undo what a confirmed line became, so it waits for review again",
            description = "A line that paid an invoice or dues takes the payment back, a line booked as a new booking"
                    + " removes it, a line matched to a booking already there lets go of it, and a line left out is"
                    + " taken back. Refused in a closed year.",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "lineId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceStatementView.class)))
    private void unmatch(Context ctx) {
        var session = StationSession.from(ctx);
        var actor = access.actorOf(session);
        var statement = guards.requireStatement(actor, pathInt(ctx, "id"));
        ctx.json(statements.unmatch(actor, statement, pathInt(ctx, "lineId")));
    }

    /**
     * What becomes of lines of a statement.
     *
     * @param decisions one per line confirmed
     */
    public record FinanceStatementConfirmRequest(@Nullable List<FinanceStatementDecision> decisions) {}
}
