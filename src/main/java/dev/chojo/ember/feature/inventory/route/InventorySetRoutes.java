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
import dev.chojo.ember.feature.inventory.entity.InventorySet;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.inventory.service.InventorySetService;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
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
 * Routes for the sets of gear an inventory offers for lending.
 *
 * <p>Reading the sets needs no more than reading the inventory; making and changing them needs the right
 * to edit it, as describing its kinds for partners does. All of it belongs to lending and is shut while
 * the station does not lend.
 */
@Singleton
public class InventorySetRoutes implements Routes {

    private final InventorySetService setService;
    private final InventoryService inventoryService;

    @Inject
    public InventorySetRoutes(InventorySetService setService, InventoryService inventoryService) {
        this.setService = setService;
        this.inventoryService = inventoryService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/inventories/{inventoryId}/sets",
                this::listSets,
                StationPermission.INVENTORY_READ,
                StationModule.INVENTORY_LENDING);
        routes.post(
                prefix + "/inventories/{inventoryId}/sets",
                this::createSet,
                StationPermission.INVENTORY_EDIT,
                StationModule.INVENTORY_LENDING);
        routes.put(
                prefix + "/inventories/{inventoryId}/sets/{setId}",
                this::updateSet,
                StationPermission.INVENTORY_EDIT,
                StationModule.INVENTORY_LENDING);
        routes.delete(
                prefix + "/inventories/{inventoryId}/sets/{setId}",
                this::deleteSet,
                StationPermission.INVENTORY_EDIT,
                StationModule.INVENTORY_LENDING);
    }

    private Inventory ownedInventory(int inventoryId, StationSession session) {
        Inventory inventory = inventoryService
                .findById(inventoryId)
                .orElseThrow(InventoryRefusal.INVENTORY_NOT_HERE_BEHIND_KIND::raise);
        RouteSupport.requireSameStation(session.user(), inventory.stationId());
        return inventory;
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/sets",
            methods = HttpMethod.GET,
            summary = "List the sets of gear an inventory offers for lending",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventorySet[].class)))
    private void listSets(Context ctx) {
        int inventoryId = pathInt(ctx, "inventoryId");
        ownedInventory(inventoryId, StationSession.from(ctx));
        ctx.json(setService.findByInventory(inventoryId));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/sets",
            methods = HttpMethod.POST,
            summary = "Make a set of gear of the inventory",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SetRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = InventorySet.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void createSet(Context ctx) {
        Inventory inventory = ownedInventory(pathInt(ctx, "inventoryId"), StationSession.from(ctx));
        var body = readBody(ctx);
        ctx.status(HttpStatus.CREATED)
                .json(setService.create(inventory, body.name(), body.description(), body.position(), body.partList()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/sets/{setId}",
            methods = HttpMethod.PUT,
            summary = "Change a set's name, description, place in the list and parts",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "setId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SetRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventorySet.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void updateSet(Context ctx) {
        Inventory inventory = ownedInventory(pathInt(ctx, "inventoryId"), StationSession.from(ctx));
        var body = readBody(ctx);
        ctx.json(setService.update(
                inventory, pathInt(ctx, "setId"), body.name(), body.description(), body.position(), body.partList()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/sets/{setId}",
            methods = HttpMethod.DELETE,
            summary = "Remove a set, leaving its gear as it is",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "setId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void deleteSet(Context ctx) {
        var session = StationSession.from(ctx);
        int inventoryId = pathInt(ctx, "inventoryId");
        ownedInventory(inventoryId, session);
        setService.delete(session.stationId(), inventoryId, pathInt(ctx, "setId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    private static SetRequest readBody(Context ctx) {
        var body = ctx.bodyAsClass(SetRequest.class);
        String description = body.description();
        if (description != null && description.length() > DescriptionRequest.MAX_LENGTH) {
            throw InventoryRefusal.DESCRIPTION_TOO_LONG.raise();
        }
        return body;
    }

    /**
     * A set as it is made or changed.
     *
     * @param name        what partner stations see it as
     * @param description what they read about it, in Markdown, empty or missing for none
     * @param position    its sort position among the sets of the inventory
     * @param parts       what one set holds
     */
    public record SetRequest(
            String name,
            @Nullable String description,
            int position,
            @Nullable List<InventorySetPart> parts) {
        /** The parts, none where the list is missing. */
        public List<InventorySetPart> partList() {
            return parts == null ? List.of() : parts;
        }
    }
}
