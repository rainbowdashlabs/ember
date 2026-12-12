/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import dev.chojo.ember.feature.lending.service.LoanChargeService;
import dev.chojo.ember.feature.lending.service.LoanChargeService.ChargesView;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/** The charges of a loan to a guest or a member and the address its invoice goes to, kept by the lending managers. */
@Singleton
public class LoanChargeRoutes implements Routes {

    private final LoanChargeService service;

    @Inject
    public LoanChargeRoutes(LoanChargeService service) {
        this.service = service;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/lending/requests/{id}";
        routes.get(
                base + "/charges",
                this::charges,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.put(
                base + "/charges",
                this::replace,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.put(
                base + "/billing-address",
                this::billingAddress,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/charges",
            methods = HttpMethod.GET,
            summary = "What a loan to a guest or a member charges, with its totals and its billing address",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ChargesView.class)))
    private void charges(Context ctx) {
        ctx.json(service.view(StationSession.from(ctx).stationId(), pathInt(ctx, "id")));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/charges",
            methods = HttpMethod.PUT,
            summary = "Replaces the charges of a loan to a guest or a member, in their order",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ChargesChange.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ChargesView.class)))
    private void replace(Context ctx) {
        var change = ctx.bodyAsClass(ChargesChange.class);
        ctx.json(service.replace(StationSession.from(ctx).stationId(), pathInt(ctx, "id"), change.charges()));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/billing-address",
            methods = HttpMethod.PUT,
            summary = "Writes the address the invoice of a loan to a guest or a member goes to",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BillingAddressChange.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ChargesView.class)))
    private void billingAddress(Context ctx) {
        var change = ctx.bodyAsClass(BillingAddressChange.class);
        ctx.json(service.setBillingAddress(StationSession.from(ctx).stationId(), pathInt(ctx, "id"), change.address()));
    }

    /**
     * The charges of a loan as entered.
     *
     * @param charges the charges, in their order, none to remove every one
     */
    public record ChargesChange(@Nullable List<InvoicePositionDraft> charges) {}

    /**
     * The address an invoice goes to.
     *
     * @param address the address, blank to forget it
     */
    public record BillingAddressChange(@Nullable String address) {}
}
