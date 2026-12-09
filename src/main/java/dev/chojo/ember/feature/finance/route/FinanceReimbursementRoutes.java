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
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementGuards;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementService;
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

import java.time.LocalDate;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * Reimbursements: a member asks for money they laid out back, and the people who keep the books approve, reject
 * and pay it. Filing one takes {@link StationPermission#FINANCE_REIMBURSE}; everything else is open to every
 * signed-in member at the route, so a member keeps their own reimbursements after the permission is taken away,
 * and {@link FinanceReimbursementGuards} and the service decide who reads and handles which reimbursement.
 */
@Singleton
public class FinanceReimbursementRoutes implements Routes {
    private final FinanceReimbursementService reimbursements;
    private final FinanceReimbursementGuards guards;

    @Inject
    public FinanceReimbursementRoutes(FinanceReimbursementService reimbursements, FinanceReimbursementGuards guards) {
        this.reimbursements = reimbursements;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/finance/reimbursements";
        routes.get(base, this::handled, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base, this::submit, StationPermission.FINANCE_REIMBURSE, StationModule.FINANCE);
        routes.get(base + "/mine", this::own, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/{id}", this::get, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/{id}/file", this::file, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(base + "/{id}", this::update, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/withdraw", this::withdraw, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/approve", this::approve, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/reject", this::reject, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/payment", this::pay, StationPermission.LOGIN, StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements",
            methods = HttpMethod.GET,
            summary = "List the reimbursements whose receipts the caller reads, for paying them out",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReimbursement[].class)))
    private void handled(Context ctx) {
        ctx.json(reimbursements.handled(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/mine",
            methods = HttpMethod.GET,
            summary = "List the reimbursements the caller asked for",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReimbursement[].class)))
    private void own(Context ctx) {
        ctx.json(reimbursements.own(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements",
            methods = HttpMethod.POST,
            summary = "Ask for money laid out back, with the receipt",
            description = "Multipart: file, description, amountCents, accountId (optional).",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(type = "multipart/form-data")),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceReimbursement.class)))
    private void submit(Context ctx) {
        var created = reimbursements.submit(
                StationSession.from(ctx),
                ctx.uploadedFile("file"),
                ctx.formParam("description"),
                amountOf(ctx.formParam("amountCents")),
                optionalId(ctx.formParam("accountId")));
        ctx.status(HttpStatus.CREATED).json(created);
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}",
            methods = HttpMethod.GET,
            summary = "One reimbursement the caller reads",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReimbursement.class)))
    private void get(Context ctx) {
        ctx.json(guards.requireReimbursement(StationSession.from(ctx), pathInt(ctx, "id")));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}/file",
            methods = HttpMethod.GET,
            summary = "The receipt of a reimbursement the caller reads",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/octet-stream")))
    private void file(Context ctx) {
        var reimbursement = guards.requireReimbursement(StationSession.from(ctx), pathInt(ctx, "id"));
        var receipt = reimbursements.receipt(reimbursement).orElseThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE::raise);
        FileResponse.send(ctx, receipt.view().mimeType(), receipt.view().fileName(), receipt.data());
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a submitted reimbursement the caller asked for",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceReimbursementRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReimbursement.class)))
    private void update(Context ctx) {
        var session = StationSession.from(ctx);
        var reimbursement = guards.requireReimbursement(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceReimbursementRequest.class);
        ctx.json(reimbursements.update(
                session, reimbursement, request.description(), request.amountCents(), request.accountId()));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}/withdraw",
            methods = HttpMethod.POST,
            summary = "Take back a submitted reimbursement the caller asked for; its receipt goes with it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void withdraw(Context ctx) {
        var session = StationSession.from(ctx);
        reimbursements.withdraw(session, guards.requireReimbursement(session, pathInt(ctx, "id")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}/approve",
            methods = HttpMethod.POST,
            summary = "Approve a submitted reimbursement: put its receipt on an account and let it wait for payment",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceReimbursementApproval.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReimbursement.class)))
    private void approve(Context ctx) {
        var session = StationSession.from(ctx);
        var reimbursement = guards.requireReimbursement(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceReimbursementApproval.class);
        ctx.json(reimbursements.approve(
                session,
                reimbursement,
                request.accountId(),
                request.fundId(),
                request.categoryId(),
                request.amountCents()));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}/reject",
            methods = HttpMethod.POST,
            summary = "Turn down a reimbursement with a reason the member sees; its receipt goes",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceReimbursementRejection.class)),
            responses = @OpenApiResponse(status = "204"))
    private void reject(Context ctx) {
        var session = StationSession.from(ctx);
        var reimbursement = guards.requireReimbursement(session, pathInt(ctx, "id"));
        reimbursements.reject(
                session,
                reimbursement,
                ctx.bodyAsClass(FinanceReimbursementRejection.class).reason());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}/payment",
            methods = HttpMethod.POST,
            summary = "Pay an approved reimbursement by paying its receipt invoice",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceReimbursementPayment.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBooking.class)))
    private void pay(Context ctx) {
        var session = StationSession.from(ctx);
        var reimbursement = guards.requireReimbursement(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceReimbursementPayment.class);
        ctx.status(HttpStatus.CREATED)
                .json(reimbursements.pay(
                        session, reimbursement, request.paidOn(), request.amountCents(), request.purpose()));
    }

    private static long amountOf(@Nullable String value) {
        try {
            return value == null ? 0 : Long.parseLong(value.strip());
        } catch (NumberFormatException e) {
            throw FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE.raise();
        }
    }

    private static @Nullable Integer optionalId(@Nullable String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.valueOf(value.strip());
        } catch (NumberFormatException e) {
            throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
        }
    }

    /**
     * What a member asks back while it is submitted.
     *
     * @param description what the money was laid out for
     * @param amountCents the amount asked back, in euro cents
     * @param accountId   the account the member thinks it is paid from, or null
     */
    public record FinanceReimbursementRequest(
            @Nullable String description,
            long amountCents,
            @Nullable Integer accountId) {}

    /**
     * How a reimbursement is approved.
     *
     * @param accountId   the account it is paid from, one the caller keeps the books of
     * @param categoryId  what the money was for, a category of spending or of both directions
     * @param amountCents the amount the caller saw; approval is refused when the reimbursement asks for another one
     * @param fundId      the fund of the account it is paid from, its first fund when left out
     */
    public record FinanceReimbursementApproval(
            int accountId,
            int categoryId,
            long amountCents,
            @Nullable Integer fundId) {}

    /**
     * Why a reimbursement is turned down.
     *
     * @param reason the reason the member sees
     */
    public record FinanceReimbursementRejection(@Nullable String reason) {}

    /**
     * How a reimbursement is paid.
     *
     * @param paidOn      the day the money moved
     * @param amountCents what was paid, everything still owed when left out
     * @param purpose     what the statement shows, what the money was laid out for when left out
     */
    public record FinanceReimbursementPayment(
            LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {}
}
