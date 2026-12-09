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
import dev.chojo.ember.feature.finance.entity.ClaimView;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceClaimPayments;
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
import static dev.chojo.ember.api.RouteSupport.queryInt;

/**
 * The open items of an account, whoever owns them: invoices, dues and the dues a partner station collects here. They
 * are listed with their payments, paid in full or in part, and a single payment is taken back, each through its
 * owner, by whoever keeps the books of the account or of the item's fund. Whoever reads one fund only lists that
 * fund's items.
 */
@Singleton
public class FinanceClaimRoutes implements Routes {
    private final FinanceClaimPayments claims;
    private final FinanceAccessService access;

    /**
     * Creates the routes.
     *
     * @param claims the claims and their payments
     * @param access the access to accounts
     */
    @Inject
    public FinanceClaimRoutes(FinanceClaimPayments claims, FinanceAccessService access) {
        this.claims = claims;
        this.access = access;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/finance/accounts/{id}/claims", this::list, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                prefix + "/finance/accounts/{id}/claims/{claimId}/payments",
                this::pay,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/accounts/{id}/claims/{claimId}/payments/{bookingId}",
                this::undo,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/claims",
            methods = HttpMethod.GET,
            summary = "The open items of an account the caller may pay, with their payments, the one due first first",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams =
                    @OpenApiParam(
                            name = "fundId",
                            type = Integer.class,
                            description = "One fund, for whoever reads only that"),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ClaimView[].class)))
    private void list(Context ctx) {
        var session = StationSession.from(ctx);
        Integer fundId = queryInt(ctx, "fundId", FinanceRefusal.FUND_NOT_HERE);
        var account = fundId == null
                ? access.requireReadable(session, pathInt(ctx, "id"))
                : access.requireReadableFund(session, pathInt(ctx, "id"), fundId);
        ctx.json(claims.openViews(access.actorOf(session), account));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/claims/{claimId}/payments",
            methods = HttpMethod.POST,
            summary = "Pay on an open item of an account, in part or what is still owed, through its owner",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "claimId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ClaimPaymentRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBooking.class)))
    private void pay(Context ctx) {
        var session = StationSession.from(ctx);
        int claimId = pathInt(ctx, "claimId");
        int accountId = pathInt(ctx, "id");
        var account = access.requireBookkeeperOfFund(
                session, accountId, claims.fundOf(session.stationId(), accountId, claimId));
        var actor = access.actorOf(session);
        var claim = claims.require(actor, account, claimId);
        var request = ctx.bodyAsClass(ClaimPaymentRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(claims.pay(actor, account, claim, request.amountCents(), request.paidOn(), request.purpose()));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/claims/{claimId}/payments/{bookingId}",
            methods = HttpMethod.DELETE,
            summary = "Take back one payment of an item of an account through its owner",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "claimId", type = Integer.class, required = true),
                @OpenApiParam(name = "bookingId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void undo(Context ctx) {
        var session = StationSession.from(ctx);
        int claimId = pathInt(ctx, "claimId");
        int accountId = pathInt(ctx, "id");
        var account = access.requireBookkeeperOfFund(
                session, accountId, claims.fundOf(session.stationId(), accountId, claimId));
        var actor = access.actorOf(session);
        var claim = claims.require(actor, account, claimId);
        claims.undo(actor, account, claim, pathInt(ctx, "bookingId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * How an item is paid.
     *
     * @param paidOn      the day the money moved, the station's today when left out
     * @param amountCents what was paid, everything still owed when left out
     * @param purpose     what the statement shows, the item's purpose when left out
     */
    public record ClaimPaymentRequest(
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {}
}
