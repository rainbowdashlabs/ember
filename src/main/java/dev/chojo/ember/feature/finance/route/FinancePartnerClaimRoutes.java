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
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinancePartnerClaimService;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * The dues partner stations collect on an account here, kept as copies of their claims: a payment of a copy is taken
 * back by whoever keeps the account's books, and the partner station is told.
 */
@Singleton
public class FinancePartnerClaimRoutes implements Routes {
    private final FinancePartnerClaimService partnerClaims;
    private final FinanceAccessService access;

    /**
     * Creates the routes.
     *
     * @param partnerClaims the copies
     * @param access        the access to accounts
     */
    @Inject
    public FinancePartnerClaimRoutes(FinancePartnerClaimService partnerClaims, FinanceAccessService access) {
        this.partnerClaims = partnerClaims;
        this.access = access;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.delete(
                prefix + "/finance/accounts/{id}/claims/{claimId}/payments/{bookingId}",
                this::undo,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/claims/{claimId}/payments/{bookingId}",
            methods = HttpMethod.DELETE,
            summary = "Take back a booking that paid a partner station's dues copied here, and tell the partner",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "claimId", type = Integer.class, required = true),
                @OpenApiParam(name = "bookingId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void undo(Context ctx) {
        var session = StationSession.from(ctx);
        var account = access.requireReadable(session, pathInt(ctx, "id"));
        var copy = partnerClaims.requireCopy(account, pathInt(ctx, "claimId"));
        partnerClaims.undoCopy(ChangeActor.of(session), account, copy, pathInt(ctx, "bookingId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }
}
