/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceExpectedPayment;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceExpectedService;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * What partner stations expect on an account of this station: the dues they collect there by reference, read by
 * whoever reads the account, a reader of one fund seeing that fund's only, and their bookings taken back by whoever
 * keeps its books. A booking that took such
 * a payment is changed through it only; the partner is told of the undo.
 */
@Singleton
public class FinanceExpectedRoutes implements Routes {
    private final FinanceExpectedService expected;
    private final FinanceAccessService access;

    @Inject
    public FinanceExpectedRoutes(FinanceExpectedService expected, FinanceAccessService access) {
        this.expected = expected;
        this.access = access;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/finance/accounts/{id}/expected", this::list, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/accounts/{id}/expected/{expectedId}/payments/{bookingId}",
                this::undo,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/expected",
            methods = HttpMethod.GET,
            summary = "The payments partner stations expect on an account, open ones first",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceExpectedPayment[].class)))
    private void list(Context ctx) {
        ctx.json(expected.expectedOn(access.requireReadable(StationSession.from(ctx), pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/expected/{expectedId}/payments/{bookingId}",
            methods = HttpMethod.DELETE,
            summary = "Take back a booking that paid what a partner station expects, and tell the partner",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "expectedId", type = Integer.class, required = true),
                @OpenApiParam(name = "bookingId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void undo(Context ctx) {
        var session = StationSession.from(ctx);
        var account = access.requireReadable(session, pathInt(ctx, "id"));
        var payment = expected.requireOn(account, pathInt(ctx, "expectedId"));
        expected.undoOn(account, payment, pathInt(ctx, "bookingId"), ChangeActor.of(session));
        expected.reportSoon();
        ctx.status(HttpStatus.NO_CONTENT);
    }
}
