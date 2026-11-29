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
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.inventory.service.ItemDefectService;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * Damaged pieces: marking one damaged or repaired, and the station's list of them. Whoever may edit an
 * inventory and whoever may run inventory checks may do both, since checks are where damage turns up.
 */
@Singleton
public class ItemDefectRoutes implements Routes {

    private final ItemDefectService defectService;
    private final InventoryService inventoryService;

    @Inject
    public ItemDefectRoutes(ItemDefectService defectService, InventoryService inventoryService) {
        this.defectService = defectService;
        this.inventoryService = inventoryService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/inventories/damaged",
                this::damaged,
                StationPermission.INVENTORY_EDIT,
                StationPermission.INVENTORY_CHECK);
        routes.put(
                prefix + "/inventory-items/{id}/defect",
                this::markDamaged,
                StationPermission.INVENTORY_EDIT,
                StationPermission.INVENTORY_CHECK);
        routes.delete(
                prefix + "/inventory-items/{id}/defect",
                this::markRepaired,
                StationPermission.INVENTORY_EDIT,
                StationPermission.INVENTORY_CHECK);
    }

    @OpenApi(
            path = "/api/v1/inventories/damaged",
            methods = HttpMethod.GET,
            summary = "The station's damaged pieces, the longest damaged first",
            tags = {"Inventory"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = ItemDefectService.DamagedPiece[].class)))
    private void damaged(Context ctx) {
        ctx.json(defectService.damaged(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{id}/defect",
            methods = HttpMethod.PUT,
            summary = "Mark a piece damaged, starting a swap where a member holds it",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DefectRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ItemDefectService.Marked.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void markDamaged(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        requireHere(id, session);
        DefectRequest request = ctx.body().isBlank() ? new DefectRequest(null) : ctx.bodyAsClass(DefectRequest.class);
        ctx.json(defectService.markDamaged(session.stationId(), session.member().id(), id, request.note()));
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{id}/defect",
            methods = HttpMethod.DELETE,
            summary = "Mark a damaged piece repaired",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryItem.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void markRepaired(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        requireHere(id, session);
        ctx.json(defectService.markRepaired(id));
    }

    private void requireHere(int itemId, StationSession session) {
        inventoryService.requireOnStation(itemId, session.stationId());
    }

    /** @param note what was written about the damage, or {@code null} */
    public record DefectRequest(@Nullable String note) {}
}
