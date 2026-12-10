/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.service.LendingTermsService;
import dev.chojo.ember.feature.lending.service.LendingTermsService.BulkTermsChange;
import dev.chojo.ember.feature.lending.service.LendingTermsService.TermsChange;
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
 * The prices and limits a station sets for its members and for the public, per inventory, kind or piece. Every
 * call names its level with {@code audience}; partner stations borrow without terms.
 */
@Singleton
public class LendingTermsRoutes implements Routes {

    private final LendingTermsService service;

    @Inject
    public LendingTermsRoutes(LendingTermsService service) {
        this.service = service;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/lending/terms",
                this::list,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.put(
                prefix + "/lending/terms/bulk",
                this::setInBulk,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        for (var level : ShareLevel.values()) {
            String path = prefix + "/lending/terms/" + segment(level) + "/{id}";
            routes.put(
                    path,
                    ctx -> set(ctx, level),
                    StationPermission.INVENTORY_LENDING_MANAGER,
                    StationModule.INVENTORY_LENDING);
            routes.delete(
                    path,
                    ctx -> remove(ctx, level),
                    StationPermission.INVENTORY_LENDING_MANAGER,
                    StationModule.INVENTORY_LENDING);
        }
    }

    private static String segment(ShareLevel level) {
        return switch (level) {
            case INVENTORY -> "inventory";
            case ART -> "art";
            case ITEM -> "item";
        };
    }

    @OpenApi(
            path = "/api/v1/lending/terms",
            methods = HttpMethod.GET,
            summary = "The prices and limits of one level, members or the public",
            queryParams = @OpenApiParam(name = "audience", type = LendingAudience.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LendingTerms[].class)))
    private void list(Context ctx) {
        ctx.json(service.list(StationSession.from(ctx).stationId(), LendingAudienceParam.required(ctx)));
    }

    @OpenApi(
            path = "/api/v1/lending/terms/inventory/{id}",
            methods = HttpMethod.PUT,
            summary = "Sets the terms of one level for an inventory",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "audience", type = LendingAudience.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = TermsChange.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LendingTerms.class)),
                @OpenApiResponse(status = "204", description = "Terms holding nothing removed the row")
            })
    @OpenApi(
            path = "/api/v1/lending/terms/art/{id}",
            methods = HttpMethod.PUT,
            summary = "Sets the terms of one level for a kind",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "audience", type = LendingAudience.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = TermsChange.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LendingTerms.class)),
                @OpenApiResponse(status = "204", description = "Terms holding nothing removed the row")
            })
    @OpenApi(
            path = "/api/v1/lending/terms/item/{id}",
            methods = HttpMethod.PUT,
            summary = "Sets the terms of one level for a piece",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "audience", type = LendingAudience.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = TermsChange.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LendingTerms.class)),
                @OpenApiResponse(status = "204", description = "Terms holding nothing removed the row")
            })
    private void set(Context ctx, ShareLevel level) {
        var body = ctx.bodyAsClass(TermsChange.class);
        var written = service.set(
                StationSession.from(ctx).stationId(),
                LendingAudienceParam.required(ctx),
                level,
                pathInt(ctx, "id"),
                body);
        if (written == null) ctx.status(HttpStatus.NO_CONTENT);
        else ctx.json(written);
    }

    @OpenApi(
            path = "/api/v1/lending/terms/inventory/{id}",
            methods = HttpMethod.DELETE,
            summary = "Removes the terms of one level for an inventory",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "audience", type = LendingAudience.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    @OpenApi(
            path = "/api/v1/lending/terms/art/{id}",
            methods = HttpMethod.DELETE,
            summary = "Removes the terms of one level for a kind",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "audience", type = LendingAudience.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    @OpenApi(
            path = "/api/v1/lending/terms/item/{id}",
            methods = HttpMethod.DELETE,
            summary = "Removes the terms of one level for a piece",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "audience", type = LendingAudience.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void remove(Context ctx, ShareLevel level) {
        service.remove(
                StationSession.from(ctx).stationId(), LendingAudienceParam.required(ctx), level, pathInt(ctx, "id"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/lending/terms/bulk",
            methods = HttpMethod.PUT,
            summary = "Changes the terms of several rows at once: all are saved, or none where one is refused",
            queryParams = @OpenApiParam(name = "audience", type = LendingAudience.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BulkTermsRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void setInBulk(Context ctx) {
        var body = ctx.bodyAsClass(BulkTermsRequest.class);
        service.applyAll(StationSession.from(ctx).stationId(), LendingAudienceParam.required(ctx), body.changeList());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * Several terms changes at once.
     *
     * @param changes the changes, applied in order
     */
    public record BulkTermsRequest(@Nullable List<BulkTermsChange> changes) {
        /** The changes, none where the list is missing. */
        public List<BulkTermsChange> changeList() {
            return changes != null ? changes : List.of();
        }
    }
}
