/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.entity.LoanDocument;
import dev.chojo.ember.feature.lending.service.LoanPaperwork;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * The documents filed with a loan to a member or a guest, such as its rental agreement, for the station's lending
 * managers. They are bound to no member and kept apart from the document store, so they are read through the loan
 * only.
 */
@Singleton
public class LoanPaperworkRoutes implements Routes {

    private final LoanPaperwork paperwork;

    @Inject
    public LoanPaperworkRoutes(LoanPaperwork paperwork) {
        this.paperwork = paperwork;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/lending/requests/{id}/paperwork",
                this::list,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/requests/{id}/paperwork/{documentId}/file",
                this::file,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/paperwork",
            methods = HttpMethod.GET,
            summary = "List the documents filed with a loan to a member or a guest, such as its rental agreement",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LoanDocument[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void list(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(paperwork.documentsOf(session.stationId(), pathInt(ctx, "id")));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/paperwork/{documentId}/file",
            methods = HttpMethod.GET,
            summary = "Download a document filed with a loan to a member or a guest",
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "documentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void file(Context ctx) {
        var session = StationSession.from(ctx);
        var file = paperwork.fileOf(session.stationId(), pathInt(ctx, "id"), pathInt(ctx, "documentId"));
        MediaResponses.send(ctx, file.content(), file.fileName());
    }
}
