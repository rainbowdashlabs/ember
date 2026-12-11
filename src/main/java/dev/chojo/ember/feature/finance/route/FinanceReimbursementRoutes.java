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
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.PartnerPayee;
import dev.chojo.ember.feature.finance.entity.ReimbursementEvent;
import dev.chojo.ember.feature.finance.entity.ReimbursementTargets;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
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
 * Reimbursements: a member asks their station for money they laid out back, whoever sorts reimbursements assigns it
 * to an account and fund, and the people who keep the books there approve, reject and pay it. Filing one takes
 * {@link StationPermission#FINANCE_REIMBURSE}; everything else is open to every signed-in member at the route, so a
 * member keeps their own reimbursements after the permission is taken away, and {@link FinanceReimbursementGuards}
 * and the service decide who reads, sorts and handles which reimbursement.
 */
@Singleton
public class FinanceReimbursementRoutes implements Routes {
    private final FinanceReimbursementService reimbursements;
    private final FinanceReimbursementGuards guards;
    private final FinanceEventBudgetService eventBudgets;

    @Inject
    public FinanceReimbursementRoutes(
            FinanceReimbursementService reimbursements,
            FinanceReimbursementGuards guards,
            FinanceEventBudgetService eventBudgets) {
        this.reimbursements = reimbursements;
        this.guards = guards;
        this.eventBudgets = eventBudgets;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/finance/reimbursements";
        routes.get(base, this::handled, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base, this::submit, StationPermission.FINANCE_REIMBURSE, StationModule.FINANCE);
        routes.get(base + "/mine", this::own, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/targets", this::targets, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                base + "/events", this::events, StationPermission.LOGIN, StationModule.FINANCE, StationModule.EVENTS);
        routes.get(base + "/{id}", this::get, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/{id}/file", this::file, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/{id}/payee", this::payee, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(base + "/{id}", this::update, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/withdraw", this::withdraw, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/assignment", this::assign, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/return", this::returnToSorting, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/approve", this::approve, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/reject", this::reject, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/payment", this::pay, StationPermission.LOGIN, StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements",
            methods = HttpMethod.GET,
            summary = "List the reimbursements the caller sorts or handles, each marked with what they may do with it",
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
            path = "/api/v1/finance/reimbursements/targets",
            methods = HttpMethod.GET,
            summary = "List the accounts and funds the caller may assign reimbursements to",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ReimbursementTargets.class)))
    private void targets(Context ctx) {
        ctx.json(reimbursements.targets(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/events",
            methods = HttpMethod.GET,
            summary = "Find the appointments the caller sees, to name one on a reimbursement",
            tags = {"Finance"},
            queryParams =
                    @OpenApiParam(name = "q", type = String.class, description = "Part of the appointment's name"),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ReimbursementEvent[].class)))
    private void events(Context ctx) {
        ctx.json(eventBudgets.eventsForReimbursement(StationSession.from(ctx), ctx.queryParam("q")));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements",
            methods = HttpMethod.POST,
            summary = "Ask the station for money laid out back, with the receipt",
            description =
                    "Multipart: file, description, amountCents, and eventId for the appointment it was spent for.",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(type = "multipart/form-data")),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceReimbursement.class)))
    private void submit(Context ctx) {
        var created = reimbursements.submit(
                StationSession.from(ctx),
                ctx.uploadedFile("file"),
                ctx.formParam("description"),
                amountOf(ctx.formParam("amountCents")),
                eventOf(ctx.formParam("eventId")));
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
            path = "/api/v1/finance/reimbursements/{id}/payee",
            methods = HttpMethod.GET,
            summary = "Where the member of a reimbursement a partner forwarded here is paid to",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = PartnerPayee.class)))
    private void payee(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(reimbursements.payee(session, guards.requireReimbursement(session, pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a reimbursement the caller asked for while it is not approved",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceReimbursementRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReimbursement.class)))
    private void update(Context ctx) {
        var session = StationSession.from(ctx);
        var reimbursement = guards.requireReimbursement(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceReimbursementRequest.class);
        ctx.json(reimbursements.update(
                session, reimbursement, request.description(), request.amountCents(), request.eventId()));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}/withdraw",
            methods = HttpMethod.POST,
            summary =
                    "Take back a reimbursement the caller asked for while it is not approved; its receipt goes with it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void withdraw(Context ctx) {
        var session = StationSession.from(ctx);
        reimbursements.withdraw(session, guards.requireReimbursement(session, pathInt(ctx, "id")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}/assignment",
            methods = HttpMethod.POST,
            summary = "Assign a reimbursement to an account and fund, or forward it to a partner",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceReimbursementAssignment.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReimbursement.class)))
    private void assign(Context ctx) {
        var session = StationSession.from(ctx);
        var reimbursement = guards.requireReimbursement(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceReimbursementAssignment.class);
        ctx.json(reimbursements.assign(
                session, reimbursement, request.accountId(), request.fundId(), request.partnerAccountId()));
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}/return",
            methods = HttpMethod.POST,
            summary = "Take an assigned reimbursement back to sorting; its receipt stays",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void returnToSorting(Context ctx) {
        var session = StationSession.from(ctx);
        reimbursements.returnToSorting(session, guards.requireReimbursement(session, pathInt(ctx, "id")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/reimbursements/{id}/approve",
            methods = HttpMethod.POST,
            summary = "Approve an assigned reimbursement on its account and fund",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceReimbursementApproval.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReimbursement.class)))
    private void approve(Context ctx) {
        var session = StationSession.from(ctx);
        var reimbursement = guards.requireReimbursement(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceReimbursementApproval.class);
        ctx.json(reimbursements.approve(
                session, reimbursement, request.fundId(), request.categoryId(), request.amountCents()));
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

    private static @Nullable Integer eventOf(@Nullable String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.valueOf(value.strip());
        } catch (NumberFormatException e) {
            throw EventRefusal.EVENT_NOT_HERE.raise();
        }
    }

    private static long amountOf(@Nullable String value) {
        try {
            return value == null ? 0 : Long.parseLong(value.strip());
        } catch (NumberFormatException e) {
            throw FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE.raise();
        }
    }

    /**
     * What a member asks back while it is not approved.
     *
     * @param description what the money was laid out for
     * @param amountCents the amount asked back, in euro cents
     * @param eventId     the appointment the money was laid out for, null for none
     */
    public record FinanceReimbursementRequest(
            @Nullable String description,
            long amountCents,
            @Nullable Integer eventId) {}

    /**
     * Where a reimbursement is assigned to: an account of the station, or an account a partner station shares.
     *
     * @param accountId        the account of the station, not archived; null for a partner's account
     * @param fundId           the fund of the account, its first fund when left out; for a partner station's account
     *                         the fund as that station names it
     * @param partnerAccountId the account a partner station shares, whose books the caller keeps through the share;
     *                         null for an account of the station
     */
    public record FinanceReimbursementAssignment(
            @Nullable Integer accountId,
            @Nullable Integer fundId,
            @Nullable Integer partnerAccountId) {}

    /**
     * How an assigned reimbursement is approved.
     *
     * @param categoryId  what the money was for, a category of spending or of both directions
     * @param amountCents the amount the caller saw; approval is refused when the reimbursement asks for another one
     * @param fundId      the fund of the assigned account it is paid from, the fund it is assigned to when left out
     */
    public record FinanceReimbursementApproval(
            int categoryId, long amountCents, @Nullable Integer fundId) {}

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
