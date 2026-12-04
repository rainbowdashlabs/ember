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
import dev.chojo.ember.feature.inventory.entity.FieldConfig;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryFieldDefinition;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.service.InventoryFieldDefinitionService;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.question.FieldType;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * Routes for managing per-inventory custom field definitions.
 */
@Singleton
public class InventoryFieldDefinitionRoutes implements Routes {

    private final InventoryFieldDefinitionService fieldService;
    private final InventoryService inventoryService;

    @Inject
    public InventoryFieldDefinitionRoutes(
            InventoryFieldDefinitionService fieldService, InventoryService inventoryService) {
        this.fieldService = fieldService;
        this.inventoryService = inventoryService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/inventories/{inventoryId}/fields", this::listFields, StationPermission.INVENTORY_READ);
        routes.get(
                prefix + "/inventories/{inventoryId}/fields/resolved",
                this::listNewPieceFields,
                StationPermission.INVENTORY_READ);
        routes.get(prefix + "/inventory-items/{id}/fields", this::listItemFields, StationPermission.INVENTORY_READ);
        routes.post(prefix + "/inventories/{inventoryId}/fields", this::createField, StationPermission.INVENTORY_EDIT);
        routes.put(
                prefix + "/inventories/{inventoryId}/fields/{fieldId}",
                this::updateField,
                StationPermission.INVENTORY_EDIT);
        routes.delete(
                prefix + "/inventories/{inventoryId}/fields/{fieldId}",
                this::deleteField,
                StationPermission.INVENTORY_EDIT);
    }

    private void ownedInventory(int inventoryId, StationSession session) {
        Inventory inventory = inventoryService
                .findById(inventoryId)
                .orElseThrow(InventoryRefusal.INVENTORY_NOT_HERE_BEHIND_FIELD::raise);
        RouteSupport.requireSameStation(session.user(), inventory.stationId());
    }

    /**
     * Asserts the given field belongs to the given inventory, so a field id from another
     * inventory cannot be edited or deleted by pairing it with an owned inventory id.
     */
    private void verifyFieldInInventory(int inventoryId, int fieldId) {
        if (fieldService.findByInventory(inventoryId).stream().noneMatch(f -> f.id() == fieldId)) {
            throw InventoryRefusal.FIELD_NOT_IN_THIS_INVENTORY.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/fields",
            methods = HttpMethod.GET,
            summary = "List custom field definitions for an inventory",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = InventoryFieldDefinition[].class)))
    private void listFields(Context ctx) {
        int inventoryId = pathInt(ctx, "inventoryId");
        StationSession session = StationSession.from(ctx);
        ownedInventory(inventoryId, session);
        ctx.json(fieldService.findByInventory(inventoryId));
    }

    /**
     * The fields a new piece of the inventory gets, from the inventory and, when a kind is named,
     * from that kind.
     *
     * <p>What the creation form reads, so a chosen kind's fields show before the piece exists.
     */
    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/fields/resolved",
            methods = HttpMethod.GET,
            summary = "The custom fields a new piece of an inventory gets",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            queryParams =
                    @OpenApiParam(
                            name = "artId",
                            type = Integer.class,
                            description = "The kind chosen for the new piece"),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryFieldDefinition[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void listNewPieceFields(Context ctx) {
        int inventoryId = pathInt(ctx, "inventoryId");
        StationSession session = StationSession.from(ctx);
        ownedInventory(inventoryId, session);
        ctx.json(fieldService.resolveForNewPiece(inventoryId, optionalArtId(ctx)));
    }

    /**
     * The kind named in the query, or {@code null} when none is.
     *
     * @param ctx the request
     * @return the kind id, or {@code null}
     */
    private static @Nullable Integer optionalArtId(Context ctx) {
        return ctx.queryParam("artId") == null
                ? null
                : ctx.queryParamAsClass("artId", Integer.class).get();
    }

    /**
     * The fields that describe one piece, with the collision rule already applied.
     *
     * <p>What the item form reads, so a screen never has to work out for itself which of three
     * levels wins. A value the piece holds under a key that is not in this list is one whose kind
     * has gone: it stays on the piece and stays off the screen.
     *
     * <p>With a kind named, the fields are those the piece would have under that kind, which is what
     * the form reads while somebody picks another kind. Asked for no kind, they are the inventory's
     * and the piece's own; that wins over a kind named beside it.
     */
    @OpenApi(
            path = "/api/v1/inventory-items/{id}/fields",
            methods = HttpMethod.GET,
            summary = "The custom fields that describe one piece",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(
                        name = "artId",
                        type = Integer.class,
                        description = "Lay the fields out as if the piece had this kind"),
                @OpenApiParam(
                        name = "noKind",
                        type = Boolean.class,
                        description = "Lay the fields out as if the piece had no kind")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryFieldDefinition[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void listItemFields(Context ctx) {
        int itemId = pathInt(ctx, "id");
        StationSession session = StationSession.from(ctx);
        InventoryItem item =
                inventoryService.findItemById(itemId).orElseThrow(InventoryRefusal.ITEM_NOT_HERE_ON_FIELDS::raise);
        ownedInventory(item.inventoryId(), session);
        if (ctx.queryParamAsClass("noKind", Boolean.class).getOrDefault(false)) {
            ctx.json(fieldService.resolveForItemWithoutKind(item));
            return;
        }
        Integer artId = optionalArtId(ctx);
        ctx.json(artId == null ? fieldService.resolveForItem(item) : fieldService.resolveForItemAsKind(item, artId));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/fields",
            methods = HttpMethod.POST,
            summary = "Add a custom field definition to an inventory",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FieldDefinitionRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = InventoryFieldDefinition.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void createField(Context ctx) {
        int inventoryId = pathInt(ctx, "inventoryId");
        StationSession session = StationSession.from(ctx);
        ownedInventory(inventoryId, session);
        var body = ctx.bodyAsClass(FieldDefinitionRequest.class);
        try {
            InventoryFieldDefinition created = fieldService.create(
                    inventoryId,
                    body.artId(),
                    body.itemId(),
                    body.key(),
                    body.label(),
                    body.fieldType(),
                    body.required(),
                    body.sortOrder(),
                    body.config(),
                    body.sharedInLending());
            ctx.status(HttpStatus.CREATED).json(created);
        } catch (IllegalArgumentException ignored) {
            throw InventoryRefusal.FIELD_NOT_CREATED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/fields/{fieldId}",
            methods = HttpMethod.PUT,
            summary = "Update a custom field definition",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "fieldId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FieldUpdateRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryFieldDefinition.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void updateField(Context ctx) {
        int inventoryId = pathInt(ctx, "inventoryId");
        int fieldId = pathInt(ctx, "fieldId");
        StationSession session = StationSession.from(ctx);
        ownedInventory(inventoryId, session);
        verifyFieldInInventory(inventoryId, fieldId);
        var body = ctx.bodyAsClass(FieldUpdateRequest.class);
        try {
            fieldService
                    .update(
                            fieldId,
                            body.label(),
                            body.required(),
                            body.sortOrder(),
                            body.config(),
                            body.sharedInLending())
                    .ifPresentOrElse(ctx::json, () -> {
                        throw InventoryRefusal.FIELD_NOT_HERE_ON_CHANGE.raise();
                    });
        } catch (IllegalArgumentException ignored) {
            throw InventoryRefusal.FIELD_NOT_CHANGED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/fields/{fieldId}",
            methods = HttpMethod.DELETE,
            summary = "Delete a custom field definition",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "fieldId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void deleteField(Context ctx) {
        int inventoryId = pathInt(ctx, "inventoryId");
        int fieldId = pathInt(ctx, "fieldId");
        StationSession session = StationSession.from(ctx);
        ownedInventory(inventoryId, session);
        verifyFieldInInventory(inventoryId, fieldId);
        if (fieldService.delete(fieldId)) {
            ctx.status(HttpStatus.NO_CONTENT);
        } else {
            throw InventoryRefusal.FIELD_NOT_DELETED.raise();
        }
    }

    /**
     * Request body for creating a field definition.
     *
     * @param artId  the kind this field describes, or {@code null} when it describes the whole
     *               inventory as every field did before there were kinds
     * @param itemId the single piece this field describes, for the thing that has a plate number
     *               nothing else has, or {@code null}
     * @param sharedInLending whether partner stations see its values in lending, off when not sent
     */
    public record FieldDefinitionRequest(
            @Nullable Integer artId,
            @Nullable Integer itemId,
            String key,
            String label,
            FieldType fieldType,
            boolean required,
            int sortOrder,
            FieldConfig config,
            boolean sharedInLending) {}

    /**
     * Request body for updating a field definition.
     *
     * @param sharedInLending whether partner stations see its values in lending, or {@code null} when
     *                        not sent, which leaves it as it was
     */
    public record FieldUpdateRequest(
            String label,
            boolean required,
            int sortOrder,
            FieldConfig config,
            @Nullable Boolean sharedInLending) {}
}
