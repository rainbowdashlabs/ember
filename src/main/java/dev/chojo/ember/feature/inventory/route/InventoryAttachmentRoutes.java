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
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentOwner;
import dev.chojo.ember.feature.inventory.service.InventoryAttachmentService;
import dev.chojo.ember.feature.inventory.service.InventoryAttachmentService.ReadableFile;
import dev.chojo.ember.feature.media.route.MediaResponses;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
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
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.feature.media.route.MediaResponses.parseOptionalWidth;

/**
 * The documents of inventories, their kinds and their pieces: files of the media library hung on one of them.
 *
 * <p>Reading needs the right to read the inventory, writing the right to edit it, and every address names the
 * inventory, kind or piece, which the service checks against the station. A piece's address lists what the piece
 * shows: its own documents, its kind's and its inventory's; a station that only holds the piece reads its open
 * documents. A member reads the open documents of a piece handed to them under {@code /my-inventory-items}.
 * What a document's file is answered from is the library of the station that keeps the inventory.
 */
@Singleton
public class InventoryAttachmentRoutes implements Routes {
    private final InventoryAttachmentService attachments;
    private final MediaLibraryService media;

    @Inject
    public InventoryAttachmentRoutes(InventoryAttachmentService attachments, MediaLibraryService media) {
        this.attachments = attachments;
        this.media = media;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/inventories/{inventoryId}/attachments",
                this::listInventory,
                StationPermission.INVENTORY_READ);
        routes.post(
                prefix + "/inventories/{inventoryId}/attachments",
                this::attachInventory,
                StationPermission.INVENTORY_EDIT);
        routes.put(
                prefix + "/inventories/{inventoryId}/attachments/order",
                this::reorderInventory,
                StationPermission.INVENTORY_EDIT);
        routes.put(
                prefix + "/inventories/{inventoryId}/attachments/{attachmentId}",
                this::updateInventory,
                StationPermission.INVENTORY_EDIT);
        routes.delete(
                prefix + "/inventories/{inventoryId}/attachments/{attachmentId}",
                this::detachInventory,
                StationPermission.INVENTORY_EDIT);
        routes.get(
                prefix + "/inventories/{inventoryId}/attachments/{attachmentId}/file",
                this::fileInventory,
                StationPermission.INVENTORY_READ);
        routes.get(
                prefix + "/inventories/{inventoryId}/attachments/{attachmentId}/picture",
                this::pictureInventory,
                StationPermission.INVENTORY_READ);
        routes.get(
                prefix + "/inventories/{inventoryId}/arts/{artId}/attachments",
                this::listKind,
                StationPermission.INVENTORY_READ);
        routes.post(
                prefix + "/inventories/{inventoryId}/arts/{artId}/attachments",
                this::attachKind,
                StationPermission.INVENTORY_EDIT);
        routes.put(
                prefix + "/inventories/{inventoryId}/arts/{artId}/attachments/order",
                this::reorderKind,
                StationPermission.INVENTORY_EDIT);
        routes.put(
                prefix + "/inventories/{inventoryId}/arts/{artId}/attachments/{attachmentId}",
                this::updateKind,
                StationPermission.INVENTORY_EDIT);
        routes.delete(
                prefix + "/inventories/{inventoryId}/arts/{artId}/attachments/{attachmentId}",
                this::detachKind,
                StationPermission.INVENTORY_EDIT);
        routes.get(
                prefix + "/inventories/{inventoryId}/arts/{artId}/attachments/{attachmentId}/file",
                this::fileKind,
                StationPermission.INVENTORY_READ);
        routes.get(
                prefix + "/inventories/{inventoryId}/arts/{artId}/attachments/{attachmentId}/picture",
                this::pictureKind,
                StationPermission.INVENTORY_READ);
        routes.get(prefix + "/inventory-items/{itemId}/attachments", this::listPiece, StationPermission.INVENTORY_READ);
        routes.post(
                prefix + "/inventory-items/{itemId}/attachments", this::attachPiece, StationPermission.INVENTORY_EDIT);
        routes.put(
                prefix + "/inventory-items/{itemId}/attachments/order",
                this::reorderPiece,
                StationPermission.INVENTORY_EDIT);
        routes.put(
                prefix + "/inventory-items/{itemId}/attachments/{attachmentId}",
                this::updatePiece,
                StationPermission.INVENTORY_EDIT);
        routes.delete(
                prefix + "/inventory-items/{itemId}/attachments/{attachmentId}",
                this::detachPiece,
                StationPermission.INVENTORY_EDIT);
        routes.get(
                prefix + "/inventory-items/{itemId}/attachments/{attachmentId}/file",
                this::filePiece,
                StationPermission.INVENTORY_READ);
        routes.get(
                prefix + "/inventory-items/{itemId}/attachments/{attachmentId}/picture",
                this::picturePiece,
                StationPermission.INVENTORY_READ);
        routes.get(
                prefix + "/inventories/{inventoryId}/attachment-counts",
                this::kindCounts,
                StationPermission.INVENTORY_READ);
        routes.get(
                prefix + "/my-inventory-items/{itemId}/attachments",
                this::listMine,
                StationPermission.USER,
                StationModule.INVENTORY);
        routes.get(
                prefix + "/my-inventory-items/{itemId}/attachments/{attachmentId}/file",
                this::fileMine,
                StationPermission.USER,
                StationModule.INVENTORY);
        routes.get(
                prefix + "/my-inventory-items/{itemId}/attachments/{attachmentId}/picture",
                this::pictureMine,
                StationPermission.USER,
                StationModule.INVENTORY);
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/attachments",
            methods = HttpMethod.GET,
            summary = "List the documents of an inventory, as far as the caller may have them",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryAttachment[].class)))
    private void listInventory(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(attachments.list(
                session.stationId(),
                pathInt(ctx, "inventoryId"),
                InventoryAttachmentOwner.inventory(pathInt(ctx, "inventoryId")),
                session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/attachments",
            methods = HttpMethod.POST,
            summary = "Hang a file of the media library on an inventory",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DocumentRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = InventoryAttachment.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void attachInventory(Context ctx) {
        var request = ctx.bodyAsClass(DocumentRequest.class);
        Integer fileId = request.fileId();
        if (fileId == null) throw InventoryRefusal.DOCUMENT_FILE_NOT_CHOSEN.raise();
        ctx.status(HttpStatus.CREATED)
                .json(attachments.attach(
                        StationSession.from(ctx).stationId(),
                        pathInt(ctx, "inventoryId"),
                        InventoryAttachmentOwner.inventory(pathInt(ctx, "inventoryId")),
                        fileId,
                        request.label(),
                        Boolean.TRUE.equals(request.internal())));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/attachments/order",
            methods = HttpMethod.PUT,
            summary = "Write the order of the documents of an inventory",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DocumentOrderRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void reorderInventory(Context ctx) {
        var request = ctx.bodyAsClass(DocumentOrderRequest.class);
        attachments.reorder(
                StationSession.from(ctx).stationId(),
                pathInt(ctx, "inventoryId"),
                InventoryAttachmentOwner.inventory(pathInt(ctx, "inventoryId")),
                Objects.requireNonNullElse(request.attachmentIds(), List.of()));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/attachments/{attachmentId}",
            methods = HttpMethod.PUT,
            summary = "Write the label of a document of an inventory and whether it is internal",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DocumentRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void updateInventory(Context ctx) {
        var request = ctx.bodyAsClass(DocumentRequest.class);
        attachments.update(
                StationSession.from(ctx).stationId(),
                pathInt(ctx, "inventoryId"),
                InventoryAttachmentOwner.inventory(pathInt(ctx, "inventoryId")),
                pathInt(ctx, "attachmentId"),
                request.label(),
                request.internal(),
                request.sharedInLending(),
                request.sharedPublicly());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/attachments/{attachmentId}",
            methods = HttpMethod.DELETE,
            summary = "Take a document off an inventory, leaving the file in the library",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void detachInventory(Context ctx) {
        attachments.detach(
                StationSession.from(ctx).stationId(),
                pathInt(ctx, "inventoryId"),
                InventoryAttachmentOwner.inventory(pathInt(ctx, "inventoryId")),
                pathInt(ctx, "attachmentId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/attachments/{attachmentId}/file",
            methods = HttpMethod.GET,
            summary = "Download a document an inventory shows",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void fileInventory(Context ctx) {
        var session = StationSession.from(ctx);
        sendFile(
                ctx,
                attachments.readable(
                        session.stationId(),
                        pathInt(ctx, "inventoryId"),
                        InventoryAttachmentOwner.inventory(pathInt(ctx, "inventoryId")),
                        pathInt(ctx, "attachmentId"),
                        session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/attachments/{attachmentId}/picture",
            methods = HttpMethod.GET,
            summary = "The picture of a document an inventory shows",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void pictureInventory(Context ctx) {
        var session = StationSession.from(ctx);
        sendPicture(
                ctx,
                attachments.readable(
                        session.stationId(),
                        pathInt(ctx, "inventoryId"),
                        InventoryAttachmentOwner.inventory(pathInt(ctx, "inventoryId")),
                        pathInt(ctx, "attachmentId"),
                        session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/arts/{artId}/attachments",
            methods = HttpMethod.GET,
            summary = "List the documents of a kind, as far as the caller may have them",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "artId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryAttachment[].class)))
    private void listKind(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(attachments.list(
                session.stationId(),
                pathInt(ctx, "inventoryId"),
                InventoryAttachmentOwner.kind(pathInt(ctx, "artId")),
                session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/arts/{artId}/attachments",
            methods = HttpMethod.POST,
            summary = "Hang a file of the media library on a kind",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "artId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DocumentRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = InventoryAttachment.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void attachKind(Context ctx) {
        var request = ctx.bodyAsClass(DocumentRequest.class);
        Integer fileId = request.fileId();
        if (fileId == null) throw InventoryRefusal.DOCUMENT_FILE_NOT_CHOSEN.raise();
        ctx.status(HttpStatus.CREATED)
                .json(attachments.attach(
                        StationSession.from(ctx).stationId(),
                        pathInt(ctx, "inventoryId"),
                        InventoryAttachmentOwner.kind(pathInt(ctx, "artId")),
                        fileId,
                        request.label(),
                        Boolean.TRUE.equals(request.internal())));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/arts/{artId}/attachments/order",
            methods = HttpMethod.PUT,
            summary = "Write the order of the documents of a kind",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "artId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DocumentOrderRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void reorderKind(Context ctx) {
        var request = ctx.bodyAsClass(DocumentOrderRequest.class);
        attachments.reorder(
                StationSession.from(ctx).stationId(),
                pathInt(ctx, "inventoryId"),
                InventoryAttachmentOwner.kind(pathInt(ctx, "artId")),
                Objects.requireNonNullElse(request.attachmentIds(), List.of()));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/arts/{artId}/attachments/{attachmentId}",
            methods = HttpMethod.PUT,
            summary = "Write the label of a document of a kind and whether it is internal",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "artId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DocumentRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void updateKind(Context ctx) {
        var request = ctx.bodyAsClass(DocumentRequest.class);
        attachments.update(
                StationSession.from(ctx).stationId(),
                pathInt(ctx, "inventoryId"),
                InventoryAttachmentOwner.kind(pathInt(ctx, "artId")),
                pathInt(ctx, "attachmentId"),
                request.label(),
                request.internal(),
                request.sharedInLending(),
                request.sharedPublicly());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/arts/{artId}/attachments/{attachmentId}",
            methods = HttpMethod.DELETE,
            summary = "Take a document off a kind, leaving the file in the library",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "artId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void detachKind(Context ctx) {
        attachments.detach(
                StationSession.from(ctx).stationId(),
                pathInt(ctx, "inventoryId"),
                InventoryAttachmentOwner.kind(pathInt(ctx, "artId")),
                pathInt(ctx, "attachmentId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/arts/{artId}/attachments/{attachmentId}/file",
            methods = HttpMethod.GET,
            summary = "Download a document a kind shows",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "artId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void fileKind(Context ctx) {
        var session = StationSession.from(ctx);
        sendFile(
                ctx,
                attachments.readable(
                        session.stationId(),
                        pathInt(ctx, "inventoryId"),
                        InventoryAttachmentOwner.kind(pathInt(ctx, "artId")),
                        pathInt(ctx, "attachmentId"),
                        session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/arts/{artId}/attachments/{attachmentId}/picture",
            methods = HttpMethod.GET,
            summary = "The picture of a document a kind shows",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "artId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void pictureKind(Context ctx) {
        var session = StationSession.from(ctx);
        sendPicture(
                ctx,
                attachments.readable(
                        session.stationId(),
                        pathInt(ctx, "inventoryId"),
                        InventoryAttachmentOwner.kind(pathInt(ctx, "artId")),
                        pathInt(ctx, "attachmentId"),
                        session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{itemId}/attachments",
            methods = HttpMethod.GET,
            summary = "List the documents a piece shows, its kind's and its inventory's included, as far as allowed",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "itemId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryAttachment[].class)))
    private void listPiece(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(attachments.listForPiece(
                session.stationId(), pathInt(ctx, "itemId"), session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{itemId}/attachments",
            methods = HttpMethod.POST,
            summary = "Hang a file of the media library on a piece",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "itemId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DocumentRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = InventoryAttachment.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void attachPiece(Context ctx) {
        var request = ctx.bodyAsClass(DocumentRequest.class);
        Integer fileId = request.fileId();
        if (fileId == null) throw InventoryRefusal.DOCUMENT_FILE_NOT_CHOSEN.raise();
        ctx.status(HttpStatus.CREATED)
                .json(attachments.attach(
                        StationSession.from(ctx).stationId(),
                        attachments.inventoryOfPiece(pathInt(ctx, "itemId")),
                        InventoryAttachmentOwner.piece(pathInt(ctx, "itemId")),
                        fileId,
                        request.label(),
                        Boolean.TRUE.equals(request.internal())));
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{itemId}/attachments/order",
            methods = HttpMethod.PUT,
            summary = "Write the order of the documents of a piece",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "itemId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DocumentOrderRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void reorderPiece(Context ctx) {
        var request = ctx.bodyAsClass(DocumentOrderRequest.class);
        attachments.reorder(
                StationSession.from(ctx).stationId(),
                attachments.inventoryOfPiece(pathInt(ctx, "itemId")),
                InventoryAttachmentOwner.piece(pathInt(ctx, "itemId")),
                Objects.requireNonNullElse(request.attachmentIds(), List.of()));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{itemId}/attachments/{attachmentId}",
            methods = HttpMethod.PUT,
            summary = "Write the label of a document of a piece and whether it is internal",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "itemId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DocumentRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void updatePiece(Context ctx) {
        var request = ctx.bodyAsClass(DocumentRequest.class);
        attachments.update(
                StationSession.from(ctx).stationId(),
                attachments.inventoryOfPiece(pathInt(ctx, "itemId")),
                InventoryAttachmentOwner.piece(pathInt(ctx, "itemId")),
                pathInt(ctx, "attachmentId"),
                request.label(),
                request.internal(),
                request.sharedInLending(),
                request.sharedPublicly());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{itemId}/attachments/{attachmentId}",
            methods = HttpMethod.DELETE,
            summary = "Take a document off a piece, leaving the file in the library",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "itemId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void detachPiece(Context ctx) {
        attachments.detach(
                StationSession.from(ctx).stationId(),
                attachments.inventoryOfPiece(pathInt(ctx, "itemId")),
                InventoryAttachmentOwner.piece(pathInt(ctx, "itemId")),
                pathInt(ctx, "attachmentId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{itemId}/attachments/{attachmentId}/file",
            methods = HttpMethod.GET,
            summary = "Download a document a piece shows",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "itemId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void filePiece(Context ctx) {
        var session = StationSession.from(ctx);
        sendFile(
                ctx,
                attachments.readableOfPiece(
                        session.stationId(),
                        pathInt(ctx, "itemId"),
                        pathInt(ctx, "attachmentId"),
                        session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/inventory-items/{itemId}/attachments/{attachmentId}/picture",
            methods = HttpMethod.GET,
            summary = "The picture of a document a piece shows",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "itemId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void picturePiece(Context ctx) {
        var session = StationSession.from(ctx);
        sendPicture(
                ctx,
                attachments.readableOfPiece(
                        session.stationId(),
                        pathInt(ctx, "itemId"),
                        pathInt(ctx, "attachmentId"),
                        session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/inventories/{inventoryId}/attachment-counts",
            methods = HttpMethod.GET,
            summary = "How many documents each kind of an inventory has, as far as the caller sees them",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200"))
    private void kindCounts(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(attachments.kindCounts(
                session.stationId(), pathInt(ctx, "inventoryId"), session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/my-inventory-items/{itemId}/attachments",
            methods = HttpMethod.GET,
            summary = "List the open documents of a piece handed to the signed-in member",
            tags = {"Inventory"},
            pathParams = @OpenApiParam(name = "itemId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryAttachment[].class)))
    private void listMine(Context ctx) {
        ctx.json(attachments.listForMember(StationSession.from(ctx).member().id(), pathInt(ctx, "itemId")));
    }

    @OpenApi(
            path = "/api/v1/my-inventory-items/{itemId}/attachments/{attachmentId}/file",
            methods = HttpMethod.GET,
            summary = "Download an open document of a piece handed to the signed-in member",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "itemId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void fileMine(Context ctx) {
        sendFile(
                ctx,
                attachments.readableOfMember(
                        StationSession.from(ctx).member().id(), pathInt(ctx, "itemId"), pathInt(ctx, "attachmentId")));
    }

    @OpenApi(
            path = "/api/v1/my-inventory-items/{itemId}/attachments/{attachmentId}/picture",
            methods = HttpMethod.GET,
            summary = "The picture of an open document of a piece handed to the signed-in member",
            tags = {"Inventory"},
            pathParams = {
                @OpenApiParam(name = "itemId", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void pictureMine(Context ctx) {
        sendPicture(
                ctx,
                attachments.readableOfMember(
                        StationSession.from(ctx).member().id(), pathInt(ctx, "itemId"), pathInt(ctx, "attachmentId")));
    }

    private void sendFile(Context ctx, ReadableFile readable) {
        var attachment = readable.attachment();
        var file = media.read(readable.libraryId(), attachment.contentHash())
                .orElseThrow(InventoryRefusal.DOCUMENT_CONTENT_NOT_HERE::raise);
        MediaResponses.send(ctx, file, attachment.fileName());
    }

    private void sendPicture(Context ctx, ReadableFile readable) {
        var attachment = readable.attachment();
        var picture = media.readPicture(
                        readable.libraryId(),
                        attachment.contentHash(),
                        attachment.mimeType(),
                        parseOptionalWidth(ctx.queryParam("w")))
                .orElseThrow(InventoryRefusal.DOCUMENT_PICTURE_NOT_HERE::raise);
        MediaResponses.send(ctx, picture, attachment.fileName());
    }

    /**
     * A file to hang on, or what changes about a document.
     *
     * @param fileId          the file of the media library, for a new document
     * @param label           the name it is shown by, or null for the file name
     * @param internal        whether only those who edit the inventory see it, or null to keep it
     * @param sharedInLending whether lending partners see a kind's or a piece's document, or null to keep it
     * @param sharedPublicly  whether members and the public see a kind's or a piece's document, or null to keep it
     */
    public record DocumentRequest(
            @Nullable Integer fileId,
            @Nullable String label,
            @Nullable Boolean internal,
            @Nullable Boolean sharedInLending,
            @Nullable Boolean sharedPublicly) {}

    /**
     * The documents of an owner in their new order.
     *
     * @param attachmentIds the documents
     */
    public record DocumentOrderRequest(@Nullable List<Integer> attachmentIds) {}
}
