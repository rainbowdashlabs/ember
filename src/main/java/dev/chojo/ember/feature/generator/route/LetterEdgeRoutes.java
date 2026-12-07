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
import dev.chojo.ember.api.auth.StationFree;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.ClusterRefusal;
import dev.chojo.ember.feature.generator.service.LetterEdgeService;
import dev.chojo.ember.feature.generator.service.LetterEdgeService.LetterEdgeRequest;
import dev.chojo.ember.feature.generator.service.LetterEdgeService.LetterEdgeResponse;
import dev.chojo.ember.owner.Owner;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * The shared headers and footers of a station and of an association, for whoever may write their document
 * templates.
 *
 * <p>A station lists its own variants and those of its association, and changes only its own. The
 * association's routes take the association from the session and never from the request; their pictures
 * come from the association's home station.
 */
@Singleton
public class LetterEdgeRoutes implements Routes {
    private static final String KEPT_BY_THE_ASSOCIATION =
            "a variant of the association is looked up among the association's own, the one the session holds";

    private final LetterEdgeService edges;

    @Inject
    public LetterEdgeRoutes(LetterEdgeService edges) {
        this.edges = edges;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        var station = StationPermission.DOCUMENT_TEMPLATE_EDIT;
        routes.get(prefix + "/letter-edges", this::list, station);
        routes.post(prefix + "/letter-edges", this::create, station);
        routes.put(prefix + "/letter-edges/{id}", this::update, station);
        routes.delete(prefix + "/letter-edges/{id}", this::delete, station);
        var association = ClusterPermission.CLUSTER_DOCUMENT_TEMPLATE_EDIT;
        routes.get(prefix + "/cluster/letter-edges", this::associationList, association);
        routes.post(prefix + "/cluster/letter-edges", this::associationCreate, association);
        routes.put(prefix + "/cluster/letter-edges/{id}", this::associationUpdate, association);
        routes.delete(prefix + "/cluster/letter-edges/{id}", this::associationDelete, association);
    }

    @OpenApi(
            path = "/api/v1/letter-edges",
            methods = HttpMethod.GET,
            summary = "The shared headers and footers the station's letter templates may print",
            tags = {"Documents"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LetterEdgeResponse[].class)))
    private void list(Context ctx) {
        ctx.json(edges.list(StationSession.from(ctx).owner()));
    }

    @OpenApi(
            path = "/api/v1/letter-edges",
            methods = HttpMethod.POST,
            summary = "Create a shared header or footer of the station",
            tags = {"Documents"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LetterEdgeRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = LetterEdgeResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void create(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.status(HttpStatus.CREATED)
                .json(edges.create(session.owner(), ctx.bodyAsClass(LetterEdgeRequest.class), session.accountId()));
    }

    @OpenApi(
            path = "/api/v1/letter-edges/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a shared header or footer of the station, which every template printing it takes",
            tags = {"Documents"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LetterEdgeRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LetterEdgeResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void update(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(edges.update(
                session.owner(), pathInt(ctx, "id"), ctx.bodyAsClass(LetterEdgeRequest.class), session.accountId()));
    }

    @OpenApi(
            path = "/api/v1/letter-edges/{id}",
            methods = HttpMethod.DELETE,
            summary = "Delete a shared header or footer of the station that no template in use prints",
            tags = {"Documents"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void delete(Context ctx) {
        edges.delete(StationSession.from(ctx).owner(), pathInt(ctx, "id"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/cluster/letter-edges",
            methods = HttpMethod.GET,
            summary = "The shared headers and footers of the association",
            tags = {"Cluster"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LetterEdgeResponse[].class)))
    private void associationList(Context ctx) {
        ctx.json(edges.list(association(ctx)));
    }

    @OpenApi(
            path = "/api/v1/cluster/letter-edges",
            methods = HttpMethod.POST,
            summary = "Create a shared header or footer of the association",
            tags = {"Cluster"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LetterEdgeRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = LetterEdgeResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void associationCreate(Context ctx) {
        ctx.status(HttpStatus.CREATED)
                .json(edges.create(association(ctx), ctx.bodyAsClass(LetterEdgeRequest.class), accountId(ctx)));
    }

    @OpenApi(
            path = "/api/v1/cluster/letter-edges/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a shared header or footer of the association, which every template printing it takes",
            tags = {"Cluster"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LetterEdgeRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LetterEdgeResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(KEPT_BY_THE_ASSOCIATION)
    private void associationUpdate(Context ctx) {
        ctx.json(edges.update(
                association(ctx), pathInt(ctx, "id"), ctx.bodyAsClass(LetterEdgeRequest.class), accountId(ctx)));
    }

    @OpenApi(
            path = "/api/v1/cluster/letter-edges/{id}",
            methods = HttpMethod.DELETE,
            summary = "Delete a shared header or footer of the association that no template in use prints",
            tags = {"Cluster"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(KEPT_BY_THE_ASSOCIATION)
    private void associationDelete(Context ctx) {
        edges.delete(association(ctx), pathInt(ctx, "id"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    private static Owner.Association association(Context ctx) {
        return UserSession.from(ctx).association(ClusterRefusal.NO_CLUSTER_CHOSEN_FOR_DOCUMENT_TEMPLATES);
    }

    private static int accountId(Context ctx) {
        return UserSession.from(ctx).accountId();
    }
}
