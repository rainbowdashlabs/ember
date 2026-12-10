/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService.InvoicingChange;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService.InvoicingView;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Where a station books the invoices of its loans, set up by the people who manage lending. */
@Singleton
public class LendingInvoicingRoutes implements Routes {

    private final LendingInvoicingService service;

    @Inject
    public LendingInvoicingRoutes(LendingInvoicingService service) {
        this.service = service;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String path = prefix + "/lending/invoicing";
        routes.get(
                path,
                this::view,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING,
                StationModule.FINANCE);
        routes.put(
                path,
                this::set,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING,
                StationModule.FINANCE);
        routes.delete(
                path,
                this::clear,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/lending/invoicing",
            methods = HttpMethod.GET,
            summary =
                    "Where the invoices of the station's loans are booked, with the funds and categories to choose from",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoicingView.class)))
    private void view(Context ctx) {
        ctx.json(service.view(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/lending/invoicing",
            methods = HttpMethod.PUT,
            summary = "Books the invoices of the station's loans on a fund and an income category",
            description = "The caller keeps the books of the fund. A fund left out means the account's first fund.",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = InvoicingChange.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoicingView.class)))
    private void set(Context ctx) {
        ctx.json(service.set(StationSession.from(ctx), ctx.bodyAsClass(InvoicingChange.class)));
    }

    @OpenApi(
            path = "/api/v1/lending/invoicing",
            methods = HttpMethod.DELETE,
            summary = "Stops invoicing the station's loans",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoicingView.class)))
    private void clear(Context ctx) {
        ctx.json(service.clear(StationSession.from(ctx)));
    }
}
