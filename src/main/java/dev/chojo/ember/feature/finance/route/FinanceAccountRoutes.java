/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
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
 * The finance accounts a member reads. Open to every signed-in member: who reads which account is
 * decided by the account's own bookkeepers and viewers, never by a station permission.
 */
@Singleton
public class FinanceAccountRoutes implements Routes {
    private final FinanceAccessService access;

    @Inject
    public FinanceAccountRoutes(FinanceAccessService access) {
        this.access = access;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/finance/accounts", this::list, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(prefix + "/finance/accounts/{id}", this::get, StationPermission.LOGIN, StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/accounts",
            methods = HttpMethod.GET,
            summary = "List the accounts the caller reads or keeps the books of",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ReadableAccount[].class)))
    private void list(Context ctx) {
        ctx.json(access.readable(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}",
            methods = HttpMethod.GET,
            summary = "One account the caller reads",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ReadableAccount.class)))
    private void get(Context ctx) {
        ctx.json(access.requireReadable(StationSession.from(ctx), pathInt(ctx, "id")));
    }
}
