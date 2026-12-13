/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.FileResponse;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService.LoanInvoiceView;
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

/** The invoice of a loan to a guest or a member, issued, read and sent through the finances by the lending managers. */
@Singleton
public class LoanInvoiceRoutes implements Routes {

    private final LoanInvoiceService service;

    @Inject
    public LoanInvoiceRoutes(LoanInvoiceService service) {
        this.service = service;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/lending/requests/{id}/invoice";
        routes.get(
                base,
                this::view,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING,
                StationModule.FINANCE);
        routes.post(
                base,
                this::issue,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING,
                StationModule.FINANCE);
        routes.get(
                base + "/file",
                this::file,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING,
                StationModule.FINANCE);
        routes.post(
                base + "/sent",
                this::send,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/invoice",
            methods = HttpMethod.GET,
            summary = "Where the invoice of a loan to a guest or a member stands, and what keeps it from being issued",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LoanInvoiceView.class)))
    private void view(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(service.view(session, service.requireOwnedLoan(session.stationId(), pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/invoice",
            methods = HttpMethod.POST,
            summary = "Issues the invoice of a loan from its charges through the finances",
            description = "The caller keeps the books of the fund the station books its loan invoices on.",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LoanInvoiceView.class)))
    private void issue(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(service.issue(session, service.requireOwnedLoan(session.stationId(), pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/invoice/sent",
            methods = HttpMethod.POST,
            summary = "Mails the current invoice of a loan to the borrower through the finances",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LoanInvoiceView.class)))
    private void send(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(service.send(session, service.requireOwnedLoan(session.stationId(), pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/invoice/file",
            methods = HttpMethod.GET,
            summary = "Downloads the current invoice of a loan, or an earlier one by its number",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "reference", type = String.class),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/pdf")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void file(Context ctx) {
        var session = StationSession.from(ctx);
        var file = service.fileForLender(
                session.stationId(),
                service.requireOwnedLoan(session.stationId(), pathInt(ctx, "id")),
                ctx.queryParam("reference"));
        FileResponse.send(ctx, "application/pdf", file.fileName(), file.content());
    }
}
