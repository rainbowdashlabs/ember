/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.lending.service.GuestLoanService;
import dev.chojo.ember.feature.lending.service.GuestLoanService.GuestLoanAsk;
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

/** Loans the management enters for a guest, somebody outside the station known by a name and a mail address. */
@Singleton
public class LendingGuestRoutes implements Routes {

    private final GuestLoanService guests;

    @Inject
    public LendingGuestRoutes(GuestLoanService guests) {
        this.guests = guests;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(
                prefix + "/lending/guest-loans",
                this::lendToGuest,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/guest-loans",
            methods = HttpMethod.POST,
            summary =
                    "Lends gear offered to the public to a guest, agreed at once, and mails them the link to the loan",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GuestLoanAsk.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = LendingRequest.class)))
    private void lendToGuest(Context ctx) {
        var session = StationSession.from(ctx);
        var loan = guests.lendToGuest(session.stationId(), session.member().id(), ctx.bodyAsClass(GuestLoanAsk.class));
        ctx.status(HttpStatus.CREATED).json(loan);
    }
}
