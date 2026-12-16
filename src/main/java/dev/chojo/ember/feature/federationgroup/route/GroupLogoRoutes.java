/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.auth.StationFree;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federationgroup.service.GroupLogoService;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.UUID;

import static dev.chojo.ember.api.RouteSupport.pathUuid;

/**
 * The logos of the federation groups this instance hosts, served without signing in so other instances can
 * copy them for their discovery pages, as station logos are.
 */
@Singleton
public class GroupLogoRoutes implements Routes {
    private final GroupLogoService logos;

    @Inject
    public GroupLogoRoutes(GroupLogoService logos) {
        this.logos = logos;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/public/federation-groups/{groupUid}/logo", this::getLogo);
    }

    @StationFree("a federation group spans stations of several instances, and its logo is public wherever"
            + " discovery lists the group")
    @OpenApi(
            path = "/api/v1/public/federation-groups/{groupUid}/logo",
            methods = HttpMethod.GET,
            summary = "Get the logo of a federation group this instance hosts, without signing in",
            tags = {"Federation"},
            pathParams = @OpenApiParam(name = "groupUid", type = UUID.class, required = true),
            queryParams = @OpenApiParam(name = "size", type = Integer.class),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/*")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void getLogo(Context ctx) {
        UUID groupUid = pathUuid(ctx, "groupUid");
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        var logo = logos.read(groupUid, size).orElseThrow(FederationRefusal.GROUP_LOGO_NOT_HERE::raise);
        ctx.contentType(logo.contentType());
        ctx.result(logo.data());
    }
}
