/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.generator.service.DocumentGenerationService;
import dev.chojo.ember.feature.generator.service.DocumentGeneratorService.PreviewResponse;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService.DocumentTemplateResponse;
import dev.chojo.ember.feature.generator.service.TemplateLibraryService;
import dev.chojo.ember.feature.generator.service.TemplateLibraryService.LibraryEntry;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * The template library of the product, for whoever may write the station's templates: what it holds, and loading an
 * entry into a template of the station's own.
 *
 * <p>Only a station loads from the library: its entries draw rental agreements and finance documents, which an
 * association neither keeps nor issues.
 */
@Singleton
public class TemplateLibraryRoutes implements Routes {
    private final TemplateLibraryService library;
    private final DocumentGenerationService generation;

    @Inject
    public TemplateLibraryRoutes(TemplateLibraryService library, DocumentGenerationService generation) {
        this.library = library;
        this.generation = generation;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/document-template-library", this::entries, StationPermission.DOCUMENT_TEMPLATE_EDIT);
        routes.post(prefix + "/document-template-library/{key}", this::load, StationPermission.DOCUMENT_TEMPLATE_EDIT);
        routes.post(
                prefix + "/document-template-library/{key}/preview",
                this::preview,
                StationPermission.DOCUMENT_TEMPLATE_EDIT);
    }

    @OpenApi(
            path = "/api/v1/document-template-library",
            methods = HttpMethod.GET,
            summary = "The templates the station may load from the library",
            tags = {"Documents"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LibraryEntry[].class)))
    private void entries(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(library.entries(session.owner(), managesFinances(session)));
    }

    @OpenApi(
            path = "/api/v1/document-template-library/{key}",
            methods = HttpMethod.POST,
            summary = "Load a template of the library as a new template of the station",
            description = "A copy whose finance kind a template in use already draws is created archived.",
            tags = {"Documents"},
            pathParams = @OpenApiParam(name = "key", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = DocumentTemplateResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void load(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.status(HttpStatus.CREATED)
                .json(library.load(
                        session.owner(), ctx.pathParam("key"), session.accountId(), managesFinances(session)));
    }

    @OpenApi(
            path = "/api/v1/document-template-library/{key}/preview",
            methods = HttpMethod.POST,
            summary = "Draw a template of the library with made-up values, before the station loads it",
            tags = {"Documents"},
            pathParams = @OpenApiParam(name = "key", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = PreviewResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void preview(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(generation.previewLibrary(session.owner(), session.member().id(), ctx.pathParam("key")));
    }

    private static boolean managesFinances(StationSession session) {
        return session.hasPermission(StationPermission.FINANCE_MANAGER);
    }
}
