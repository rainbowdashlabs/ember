/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.ClusterPermission;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.ClusterRefusal;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.service.LetterPageDefaultService;
import dev.chojo.ember.feature.generator.service.LetterPageDefaultService.LetterPageDefault;
import dev.chojo.ember.owner.Owner;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * The page a new letter template starts with, of a station and of an association, for whoever may write their
 * document templates. The association's routes take the association from the session and never from the request.
 */
@Singleton
public class LetterPageDefaultRoutes implements Routes {
    private final LetterPageDefaultService defaults;

    @Inject
    public LetterPageDefaultRoutes(LetterPageDefaultService defaults) {
        this.defaults = defaults;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        var station = StationPermission.DOCUMENT_TEMPLATE_EDIT;
        routes.get(prefix + "/letter-page-default", this::get, station);
        routes.put(prefix + "/letter-page-default", this::save, station);
        var association = ClusterPermission.CLUSTER_DOCUMENT_TEMPLATE_EDIT;
        routes.get(prefix + "/cluster/letter-page-default", this::associationGet, association);
        routes.put(prefix + "/cluster/letter-page-default", this::associationSave, association);
    }

    @OpenApi(
            path = "/api/v1/letter-page-default",
            methods = HttpMethod.GET,
            summary = "The page a new letter template of the station starts with",
            tags = {"Documents"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LetterPageDefault.class)))
    private void get(Context ctx) {
        ctx.json(defaults.pageOf(StationSession.from(ctx).owner()));
    }

    @OpenApi(
            path = "/api/v1/letter-page-default",
            methods = HttpMethod.PUT,
            summary = "Set the page a new letter template of the station starts with",
            tags = {"Documents"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LetterPage.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LetterPageDefault.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void save(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(defaults.save(session.owner(), ctx.bodyAsClass(LetterPage.class), session.accountId()));
    }

    @OpenApi(
            path = "/api/v1/cluster/letter-page-default",
            methods = HttpMethod.GET,
            summary = "The page a new letter template of the association starts with",
            tags = {"Cluster"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LetterPageDefault.class)))
    private void associationGet(Context ctx) {
        ctx.json(defaults.pageOf(association(ctx)));
    }

    @OpenApi(
            path = "/api/v1/cluster/letter-page-default",
            methods = HttpMethod.PUT,
            summary = "Set the page a new letter template of the association starts with",
            tags = {"Cluster"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LetterPage.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LetterPageDefault.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void associationSave(Context ctx) {
        ctx.json(defaults.save(
                association(ctx),
                ctx.bodyAsClass(LetterPage.class),
                UserSession.from(ctx).accountId()));
    }

    private static Owner.Association association(Context ctx) {
        return UserSession.from(ctx).association(ClusterRefusal.NO_CLUSTER_CHOSEN_FOR_DOCUMENT_TEMPLATES);
    }
}
