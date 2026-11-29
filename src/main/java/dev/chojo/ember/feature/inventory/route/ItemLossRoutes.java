/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.inventory.entity.ItemLoss;
import dev.chojo.ember.feature.inventory.service.ItemLossService;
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

/** Booking lost and damaged pieces as replaced, and reading what a member has lost. */
@Singleton
public class ItemLossRoutes implements Routes {

    private final ItemLossService lossService;

    @Inject
    public ItemLossRoutes(ItemLossService lossService) {
        this.lossService = lossService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.put(
                prefix + "/inventory-items/{id}/replaced",
                this::markReplaced,
                StationPermission.INVENTORY_EDIT,
                StationModule.INVENTORY);
        routes.get(
                prefix + "/station-members/{memberId}/inventory-losses",
                this::losses,
                StationPermission.INVENTORY_READ,
                StationModule.INVENTORY);
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{id}/replaced",
            methods = HttpMethod.PUT,
            summary = "Book a lost or damaged piece as replaced, which deletes it and keeps it in the loss book",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ItemLoss.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void markReplaced(Context ctx) {
        StationSession session = StationSession.from(ctx);
        ctx.json(lossService.markReplaced(
                session.stationId(),
                pathInt(ctx, "id"),
                session.member().id(),
                InventoryRoutes.describingClusterId(session.user())));
    }

    @OpenApi(
            path = "/api/v1/station-members/{memberId}/inventory-losses",
            methods = HttpMethod.GET,
            summary = "What a member has lost and got replaced, the latest first",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ItemLoss[].class)))
    private void losses(Context ctx) {
        ctx.json(lossService.lossesOf(StationSession.from(ctx).stationId(), pathInt(ctx, "memberId")));
    }
}
