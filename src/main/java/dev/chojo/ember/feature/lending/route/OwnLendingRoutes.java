/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.RouteSupport;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingDocument;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductDays;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductDetail;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductList;
import dev.chojo.ember.feature.federation.service.LendingDays;
import dev.chojo.ember.feature.lending.service.GuestCatalogService;
import dev.chojo.ember.feature.lending.service.LevelCatalog;
import dev.chojo.ember.feature.lending.service.OwnCatalogService;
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

import java.time.LocalDate;
import java.util.UUID;

/**
 * The station's own catalog for its members: what is shared at the members' level, product by product, with its
 * days, photos, the documents marked public and the members' prices. Only somebody who may borrow from the station reaches it.
 */
@Singleton
public class OwnLendingRoutes implements Routes {
    private final OwnCatalogService catalog;
    private final GuestCatalogService guestCatalog;

    @Inject
    public OwnLendingRoutes(OwnCatalogService catalog, GuestCatalogService guestCatalog) {
        this.catalog = catalog;
        this.guestCatalog = guestCatalog;
    }

    /**
     * The catalog a call reads: the members' level, or with {@code audience=PUBLIC} the public level as a lending
     * manager reads it to lend to a guest.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when somebody who does not manage lending asks for the
     *                                                     public level, or the level is none of the two
     */
    private LevelCatalog catalogOf(Context ctx) {
        String audience = ctx.queryParam("audience");
        if (audience == null || audience.isBlank() || "MEMBERS".equals(audience)) return catalog;
        if (!"PUBLIC".equals(audience)) throw FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise();
        if (!StationSession.from(ctx).hasPermission(StationPermission.INVENTORY_LENDING_MANAGER)) {
            throw GeneralRefusal.ROUTE_PERMISSION_MISSING.raise();
        }
        return guestCatalog;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/lending/own/products",
                this::listProducts,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/products/{inventoryId}",
                this::product,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/products/{inventoryId}/days",
                this::productDays,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/products/{inventoryId}/documents",
                this::documents,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/products/{inventoryId}/documents/{documentId}/file",
                this::documentFile,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/pictures/{pictureKey}",
                this::picture,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/own/products",
            methods = HttpMethod.GET,
            summary = "What the station offers its members, one product per inventory, with the members' prices",
            queryParams = {
                @OpenApiParam(name = "audience", description = "PUBLIC for the public level, lending managers only"),
                @OpenApiParam(name = "q", description = "Search over names and descriptions"),
                @OpenApiParam(name = "from", description = "First day wanted, yyyy-MM-dd"),
                @OpenApiParam(name = "to", description = "Last day wanted, yyyy-MM-dd")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProductList.class)))
    private void listProducts(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(catalogOf(ctx).products(session.stationId(), ctx.queryParam("q"), day(ctx, "from"), day(ctx, "to")));
    }

    @OpenApi(
            path = "/api/v1/lending/own/products/{inventoryId}",
            methods = HttpMethod.GET,
            summary = "One product the station offers its members, with its kinds, pieces and the members' prices",
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(name = "audience", description = "PUBLIC for the public level, lending managers only"),
                @OpenApiParam(name = "from", description = "First day wanted, yyyy-MM-dd"),
                @OpenApiParam(name = "to", description = "Last day wanted, yyyy-MM-dd")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProductDetail.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void product(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(catalogOf(ctx)
                .product(
                        session.stationId(),
                        RouteSupport.pathInt(ctx, "inventoryId"),
                        day(ctx, "from"),
                        day(ctx, "to")));
    }

    @OpenApi(
            path = "/api/v1/lending/own/products/{inventoryId}/days",
            methods = HttpMethod.GET,
            summary = "What is free of a product the station offers its members on each day of a month",
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(name = "audience", description = "PUBLIC for the public level, lending managers only"),
                @OpenApiParam(name = "month", required = true, description = "The month, yyyy-MM"),
                @OpenApiParam(name = "itemId", type = Integer.class, description = "One single piece")
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RemoteProductDays.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void productDays(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(catalogOf(ctx)
                .days(
                        session.stationId(),
                        RouteSupport.pathInt(ctx, "inventoryId"),
                        ctx.queryParam("month"),
                        itemParam(ctx)));
    }

    @OpenApi(
            path = "/api/v1/lending/own/pictures/{pictureKey}",
            methods = HttpMethod.GET,
            summary = "A photo of gear the station offers its members",
            pathParams = @OpenApiParam(name = "pictureKey", type = UUID.class, required = true),
            queryParams = @OpenApiParam(name = "size", type = Integer.class, description = "Side in pixels"),
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void picture(Context ctx) {
        var session = StationSession.from(ctx);
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        var photo = catalogOf(ctx)
                .picture(
                        session.stationId(),
                        RouteSupport.pathUuid(ctx, "pictureKey").toString(),
                        size);
        ctx.contentType(photo.contentType());
        ctx.header("Cache-Control", "private, max-age=86400");
        ctx.result(photo.data());
    }

    @OpenApi(
            path = "/api/v1/lending/own/products/{inventoryId}/documents",
            methods = HttpMethod.GET,
            summary = "The documents the station shows its members with a product",
            pathParams = @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RemoteLendingDocument[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void documents(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(catalogOf(ctx).documents(session.stationId(), RouteSupport.pathInt(ctx, "inventoryId")).stream()
                .map(RemoteLendingDocument::of)
                .toList());
    }

    @OpenApi(
            path = "/api/v1/lending/own/products/{inventoryId}/documents/{documentId}/file",
            methods = HttpMethod.GET,
            summary = "Download a document the station shows its members with a product",
            pathParams = {
                @OpenApiParam(name = "inventoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "documentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void documentFile(Context ctx) {
        var session = StationSession.from(ctx);
        var file = catalogOf(ctx)
                .document(
                        session.stationId(),
                        RouteSupport.pathInt(ctx, "inventoryId"),
                        RouteSupport.pathInt(ctx, "documentId"));
        MediaResponses.send(ctx, file.content(), file.fileName());
    }

    private static @Nullable LocalDate day(Context ctx, String name) {
        return LendingDays.parse(ctx.queryParam(name));
    }

    private static @Nullable Integer itemParam(Context ctx) {
        String value = ctx.queryParam("itemId");
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            throw FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise();
        }
    }
}
