/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.RouteSupport;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryFieldDefinition;
import dev.chojo.ember.feature.inventory.entity.ItemFieldValues;
import dev.chojo.ember.feature.inventory.service.InventoryBatchService;
import dev.chojo.ember.feature.inventory.service.InventoryBatchService.PieceBatchResult;
import dev.chojo.ember.feature.inventory.service.InventoryService;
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

/**
 * Changes to several pieces of one inventory at once, made from the stock page's selection: their place,
 * one field value, or their ids.
 */
@Singleton
public class InventoryBatchRoutes implements Routes {
    private final InventoryBatchService batchService;
    private final InventoryService inventoryService;

    @Inject
    public InventoryBatchRoutes(InventoryBatchService batchService, InventoryService inventoryService) {
        this.batchService = batchService;
        this.inventoryService = inventoryService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(
                prefix + "/inventories/{id}/items/container/batch", this::place, StationPermission.INVENTORY_STORAGE);
        routes.post(prefix + "/inventories/{id}/items/field/batch", this::setField, StationPermission.INVENTORY_EDIT);
        routes.post(
                prefix + "/inventories/{id}/items/field/common", this::commonFields, StationPermission.INVENTORY_EDIT);
        routes.post(
                prefix + "/inventories/{id}/items/internal-id/clear", this::clearIds, StationPermission.INVENTORY_EDIT);
    }

    @OpenApi(
            path = "/api/v1/inventories/{id}/items/container/batch",
            methods = HttpMethod.POST,
            summary = "Put several pieces of an inventory into one box, or take them out of their boxes",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BatchPlaceRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = PieceBatchResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void place(Context ctx) {
        StationSession session = StationSession.from(ctx);
        Inventory inventory = ownedInventory(pathInt(ctx, "id"), session);
        var request = ctx.bodyAsClass(BatchPlaceRequest.class);
        ctx.json(batchService.place(inventory.stationId(), inventory.id(), request.itemIds(), request.containerId()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{id}/items/field/batch",
            methods = HttpMethod.POST,
            summary = "Set one field value on several pieces of an inventory, or empty it",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BatchFieldRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = PieceBatchResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setField(Context ctx) {
        StationSession session = StationSession.from(ctx);
        Inventory inventory = ownedInventory(pathInt(ctx, "id"), session);
        var request = ctx.bodyAsClass(BatchFieldRequest.class);
        ctx.json(batchService.setField(
                inventory.id(),
                request.itemIds(),
                request.key(),
                request.value(),
                InventoryRoutes.describingClusterId(session.user())));
    }

    @OpenApi(
            path = "/api/v1/inventories/{id}/items/field/common",
            methods = HttpMethod.POST,
            summary = "List the fields every one of several pieces of an inventory has",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BatchPiecesRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryFieldDefinition[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void commonFields(Context ctx) {
        StationSession session = StationSession.from(ctx);
        Inventory inventory = ownedInventory(pathInt(ctx, "id"), session);
        var request = ctx.bodyAsClass(BatchPiecesRequest.class);
        ctx.json(batchService.commonFields(inventory.id(), request.itemIds()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{id}/items/internal-id/clear",
            methods = HttpMethod.POST,
            summary = "Take the ids of several pieces of an inventory away",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BatchPiecesRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = PieceBatchResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void clearIds(Context ctx) {
        StationSession session = StationSession.from(ctx);
        Inventory inventory = ownedInventory(pathInt(ctx, "id"), session);
        var request = ctx.bodyAsClass(BatchPiecesRequest.class);
        ctx.json(batchService.clearIds(
                inventory.id(), request.itemIds(), InventoryRoutes.describingClusterId(session.user())));
    }

    private Inventory ownedInventory(int inventoryId, StationSession session) {
        Inventory inventory =
                inventoryService.findById(inventoryId).orElseThrow(InventoryRefusal.INVENTORY_NOT_HERE::raise);
        RouteSupport.requireSameStation(session.user(), inventory.stationId());
        return inventory;
    }

    /**
     * Pieces to put into one box.
     *
     * @param itemIds     the pieces
     * @param containerId the box, or {@code null} to take them out of their boxes
     */
    public record BatchPlaceRequest(
            List<Integer> itemIds, @Nullable Integer containerId) {}

    /**
     * One field value for several pieces.
     *
     * @param itemIds the pieces
     * @param key     the field, which every piece has to have
     * @param value   the value, or {@code null} to empty the field
     */
    public record BatchFieldRequest(List<Integer> itemIds, String key, ItemFieldValues.@Nullable FieldValue value) {}

    /**
     * Pieces a change is made to.
     *
     * @param itemIds the pieces
     */
    public record BatchPiecesRequest(List<Integer> itemIds) {}
}
