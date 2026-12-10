/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.FinanceOwnIssuedInvoice;
import dev.chojo.ember.feature.finance.service.FinanceOwnDonationGuards;
import dev.chojo.ember.feature.finance.service.FinanceOwnInvoiceService;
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
 * The invoices the organisation issued to the caller or somebody in their care, under the caller's own finances. The
 * PDF is read through the route for the caller's own documents.
 */
@Singleton
public class FinanceOwnInvoiceRoutes implements Routes {
    private final FinanceOwnInvoiceService invoices;
    private final FinanceOwnDonationGuards guards;

    @Inject
    public FinanceOwnInvoiceRoutes(FinanceOwnInvoiceService invoices, FinanceOwnDonationGuards guards) {
        this.invoices = invoices;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/finance/me/invoices", this::own, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/finance/me/invoices/{id}/payment-code",
                this::paymentCode,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/me/invoices",
            methods = HttpMethod.GET,
            summary = "The invoices issued to the caller or a child they look after, with what is still open",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceOwnIssuedInvoice[].class)))
    private void own(Context ctx) {
        ctx.json(invoices.own(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/me/invoices/{id}/payment-code",
            methods = HttpMethod.GET,
            summary =
                    "A payment code for what is still open of an invoice issued to the caller or a child they look after",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/png")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void paymentCode(Context ctx) {
        var session = StationSession.from(ctx);
        var document = guards.requireOwnDocument(session, pathInt(ctx, "id"));
        byte[] code = invoices.paymentCode(session, document);
        ctx.contentType("image/png");
        ctx.header("Cache-Control", "no-store");
        ctx.result(code);
    }
}
