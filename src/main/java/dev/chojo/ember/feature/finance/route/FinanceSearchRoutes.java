/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.FinanceSearchHit;
import dev.chojo.ember.feature.finance.service.FinanceSearchService;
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

/**
 * The finances' part of the quick search. Open to every signed-in member at the route; the service finds only what
 * the caller reads, and nothing for somebody who reads no account or fund.
 */
@Singleton
public class FinanceSearchRoutes implements Routes {
    private final FinanceSearchService search;

    @Inject
    public FinanceSearchRoutes(FinanceSearchService search) {
        this.search = search;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/finance/search", this::search, StationPermission.LOGIN, StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/search",
            methods = HttpMethod.GET,
            summary = "Find invoices, payment references, bookings and donation receipts by their number",
            tags = {"Finance"},
            queryParams =
                    @OpenApiParam(
                            name = "q",
                            type = String.class,
                            description = "What was typed, at least two characters"),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceSearchHit[].class)))
    private void search(Context ctx) {
        ctx.json(search.search(StationSession.from(ctx), ctx.queryParam("q")));
    }
}
