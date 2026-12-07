/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.RouteSupport;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingDocument;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductDays;
import dev.chojo.ember.feature.federation.service.LendingCatalogService;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.KindOffers;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductDetail;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductList;
import dev.chojo.ember.feature.federation.service.LendingDays;
import dev.chojo.ember.feature.federation.service.LendingDocumentService;
import dev.chojo.ember.feature.federation.service.LendingPictureService;
import dev.chojo.ember.feature.federation.service.LendingService;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.route.MediaResponses;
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
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.Base64;
import java.util.UUID;

/**
 * Consumer endpoints for inventory offered by federation partners. Lending has no local
 * counterpart to this listing - it only exists as an aggregation across partners. The endpoints
 * an owning station serves to its partners live in {@link RemoteLendingRoutes}. The photos of what
 * partners offer come from this instance's own copies, never from the partner's address.
 */
@Singleton
public class FederatedLendingRoutes implements Routes {
    private static final Logger log = LoggerFactory.getLogger(FederatedLendingRoutes.class);

    private final LendingService service;

    private final LendingPictureService pictures;

    private final LendingCatalogService catalog;

    private final LendingDocumentService documents;

    @Inject
    public FederatedLendingRoutes(
            LendingService service,
            LendingPictureService pictures,
            LendingCatalogService catalog,
            LendingDocumentService documents) {
        this.service = service;
        this.pictures = pictures;
        this.catalog = catalog;
        this.documents = documents;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/federated/lending/kinds",
                this::listKinds,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/federated/lending/products",
                this::listProducts,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/federated/lending/products/{stationUid}/{inventoryId}",
                this::product,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/federated/lending/products/{stationUid}/{inventoryId}/days",
                this::productDays,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/federated/lending/pictures/{stationUid}/{pictureKey}",
                this::picture,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/federated/lending/products/{stationUid}/{inventoryId}/documents",
                this::documents,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/federated/lending/products/{stationUid}/{inventoryId}/documents/{documentId}/file",
                this::documentFile,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/federated/lending/products/{stationUid}/{inventoryId}/documents",
            methods = HttpMethod.GET,
            summary = "The documents a lending partner shows with the kinds and single pieces of a product",
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RemoteLendingDocument[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void documents(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(documents.partnerDocuments(
                session.stationId(),
                RouteSupport.pathUuid(ctx, "stationUid"),
                RouteSupport.pathInt(ctx, "inventoryId")));
    }

    /**
     * One of those documents, fetched from the lending partner and handed to the browser as an ordinary file.
     */
    @OpenApi(
            path = "/api/v1/federated/lending/products/{stationUid}/{inventoryId}/documents/{documentId}/file",
            methods = HttpMethod.GET,
            summary = "Download a document a lending partner shows with a product",
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "documentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void documentFile(Context ctx) {
        var session = StationSession.from(ctx);
        var content = documents.partnerDocument(
                session.stationId(),
                RouteSupport.pathUuid(ctx, "stationUid"),
                RouteSupport.pathInt(ctx, "inventoryId"),
                RouteSupport.pathInt(ctx, "documentId"));
        String encoded = content == null ? null : content.base64();
        if (encoded == null) throw FederationRefusal.LENDING_DOCUMENT_UNREADABLE.raise();
        byte[] data;
        try {
            data = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException e) {
            log.warn("A lending partner answered with a document this instance cannot read", e);
            throw FederationRefusal.LENDING_DOCUMENT_UNREADABLE.raise();
        }
        MediaResponses.send(ctx, new MediaContent(data, content.mimeType()), content.fileName());
    }

    @OpenApi(
            path = "/api/v1/federated/lending/pictures/{stationUid}/{pictureKey}",
            methods = HttpMethod.GET,
            summary = "The photo a partner station shows offered gear with",
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "pictureKey", type = UUID.class, required = true)
            },
            queryParams = @OpenApiParam(name = "size", type = Integer.class, description = "Side in pixels"),
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void picture(Context ctx) {
        var session = StationSession.from(ctx);
        UUID partner = RouteSupport.pathUuid(ctx, "stationUid");
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        UUID pictureKey = RouteSupport.pathUuid(ctx, "pictureKey");
        var photo = pictures.federatedPicture(session.stationId(), partner, pictureKey, size);
        ctx.contentType(photo.contentType());
        ctx.header("Cache-Control", "private, max-age=86400");
        ctx.result(photo.data());
    }

    @OpenApi(
            path = "/api/v1/federated/lending/products",
            methods = HttpMethod.GET,
            summary = "What the lending partners offer, one product per inventory, nearest first",
            queryParams = {
                @OpenApiParam(name = "q", description = "Search over names and descriptions"),
                @OpenApiParam(name = "from", description = "First day wanted, yyyy-MM-dd"),
                @OpenApiParam(name = "to", description = "Last day wanted, yyyy-MM-dd")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProductList.class)))
    private void listProducts(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(catalog.findProducts(
                session.stationId(), ctx.queryParam("q"), dayParam(ctx, "from"), dayParam(ctx, "to")));
    }

    @OpenApi(
            path = "/api/v1/federated/lending/products/{stationUid}/{inventoryId}",
            methods = HttpMethod.GET,
            summary = "One product of a lending partner with its kinds or single pieces",
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true)
            },
            queryParams = {
                @OpenApiParam(name = "from", description = "First day wanted, yyyy-MM-dd"),
                @OpenApiParam(name = "to", description = "Last day wanted, yyyy-MM-dd")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProductDetail.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void product(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(catalog.findProduct(
                session.stationId(),
                RouteSupport.pathUuid(ctx, "stationUid"),
                RouteSupport.pathInt(ctx, "inventoryId"),
                dayParam(ctx, "from"),
                dayParam(ctx, "to")));
    }

    @OpenApi(
            path = "/api/v1/federated/lending/products/{stationUid}/{inventoryId}/days",
            methods = HttpMethod.GET,
            summary = "What is free of a partner's product on each day of a month",
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true)
            },
            queryParams = {
                @OpenApiParam(name = "month", required = true, description = "The month, yyyy-MM"),
                @OpenApiParam(name = "itemId", type = Integer.class, description = "One single piece")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RemoteProductDays.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void productDays(Context ctx) {
        var session = StationSession.from(ctx);
        String itemParam = ctx.queryParam("itemId");
        Integer itemId;
        try {
            itemId = itemParam == null || itemParam.isBlank() ? null : Integer.valueOf(itemParam);
        } catch (NumberFormatException e) {
            throw FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise();
        }
        ctx.json(catalog.findProductDays(
                session.stationId(),
                RouteSupport.pathUuid(ctx, "stationUid"),
                RouteSupport.pathInt(ctx, "inventoryId"),
                ctx.queryParam("month"),
                itemId));
    }

    private static @Nullable LocalDate dayParam(Context ctx, String name) {
        return LendingDays.parse(ctx.queryParam(name));
    }

    @OpenApi(
            path = "/api/v1/federated/lending/kinds",
            methods = HttpMethod.GET,
            summary = "What lending partners have free per kind over some days",
            queryParams = {
                @OpenApiParam(name = "from", description = "First day wanted, yyyy-MM-dd; today when left out"),
                @OpenApiParam(name = "to", description = "Last day wanted, yyyy-MM-dd")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = KindOffers.class)))
    private void listKinds(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(catalog.findKindOffers(session.stationId(), dayParam(ctx, "from"), dayParam(ctx, "to")));
    }
}
