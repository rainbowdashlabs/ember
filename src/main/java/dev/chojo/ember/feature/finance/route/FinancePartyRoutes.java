/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.FinancePartyPanel;
import dev.chojo.ember.feature.finance.service.FinancePartyGuards;
import dev.chojo.ember.feature.finance.service.FinancePartyService;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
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
 * The finance panel of a member or an address book entry, for whoever keeps the books of an account or a fund or sorts
 * the reimbursements, each part as far as they reach.
 */
@Singleton
public class FinancePartyRoutes implements Routes {
    private final FinancePartyService parties;
    private final FinancePartyGuards guards;

    @Inject
    public FinancePartyRoutes(FinancePartyService parties, FinancePartyGuards guards) {
        this.parties = parties;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/finance/parties";
        routes.get(base + "/members/{id}", this::member, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/counterparties/{id}", this::counterparty, StationPermission.LOGIN, StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/parties/members/{id}",
            methods = HttpMethod.GET,
            summary = "What the caller may see of the finances of one member",
            description = "Claims and bookings on the accounts and funds the caller reads, the member's reimbursements"
                    + " the caller sorts or handles, the documents addressed to them, and whether bank details are"
                    + " stored, without the IBAN.",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinancePartyPanel.class)))
    private void member(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(parties.panel(session, guards.requireMember(session, pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/parties/counterparties/{id}",
            methods = HttpMethod.GET,
            summary = "What the caller may see of the finances of one address book entry",
            description = "Claims and bookings on the accounts and funds the caller reads, the documents addressed to"
                    + " the entry, and whether it holds an IBAN, without the IBAN.",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinancePartyPanel.class)))
    private void counterparty(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(parties.panel(session, guards.requireCounterparty(session, pathInt(ctx, "id"))));
    }
}
