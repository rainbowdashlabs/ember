/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.FinanceOverview;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinancePublicBudget;
import dev.chojo.ember.feature.finance.service.FinanceOverviewService;
import dev.chojo.ember.feature.page.service.PublicSiteService;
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
 * A station's finances at a glance. The overview is open to every signed-in member at the route and shows
 * what the service lets them read. The public budget list serves the budget block on a station's public pages,
 * behind the same switch as those pages.
 */
@Singleton
public class FinanceOverviewRoutes implements Routes {
    private final FinanceOverviewService overview;
    private final PublicSiteService site;

    @Inject
    public FinanceOverviewRoutes(FinanceOverviewService overview, PublicSiteService site) {
        this.overview = overview;
        this.site = site;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/finance/overview", this::overview, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(prefix + "/public/pages/{stationUid}/finance-budgets", this::publicBudgets);
    }

    @OpenApi(
            path = "/api/v1/finance/overview",
            methods = HttpMethod.GET,
            summary = "The caller's overview of the station's finances",
            description = "Accounts, waiting invoices and category sums cover only what the caller reads;"
                    + " budgets follow the station's budget visibility.",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceOverview.class)))
    private void overview(Context ctx) {
        ctx.json(overview.overview(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/public/pages/{stationUid}/finance-budgets",
            methods = HttpMethod.GET,
            summary = "The running budgets a station shows on its public pages",
            description = "Empty unless the station runs its finances and opens its budgets to the public.",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "stationUid", required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinancePublicBudget[].class)))
    private void publicBudgets(Context ctx) {
        ctx.json(overview.publicBudgets(site.openStation(ctx.pathParam("stationUid"))));
    }
}
