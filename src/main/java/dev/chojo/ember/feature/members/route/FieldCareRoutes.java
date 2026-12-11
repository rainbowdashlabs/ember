/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.members.entity.FieldCare;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.feature.members.service.FieldCareService;
import io.javalin.http.Context;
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

/**
 * Which member groups look after a profile field: set on the field, shown on the group.
 */
@Singleton
public class FieldCareRoutes implements Routes {
    private final FieldCareService care;

    @Inject
    public FieldCareRoutes(FieldCareService care) {
        this.care = care;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/profile-fields/{id}/caretakers", this::caretakers, StationPermission.MEMBER_FIELDS);
        routes.put(prefix + "/profile-fields/{id}/caretakers", this::replace, StationPermission.MEMBER_FIELDS);
        routes.get(prefix + "/groups/{id}/cared-fields", this::caredBy, StationPermission.MEMBER_MANAGE_GROUP);
    }

    @OpenApi(
            path = "/api/v1/profile-fields/{id}/caretakers",
            methods = HttpMethod.GET,
            summary = "The member groups looking after a profile field",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = FieldCare[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void caretakers(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(care.caretakersOf(session.stationId(), pathInt(ctx, "id")));
    }

    @OpenApi(
            path = "/api/v1/profile-fields/{id}/caretakers",
            methods = HttpMethod.PUT,
            summary = "Set the member groups looking after a profile field",
            description =
                    "Replaces every group looking after the field; an empty list leaves it to the member management.",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CaretakersRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = FieldCare[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void replace(Context ctx) {
        var session = StationSession.from(ctx);
        int fieldId = pathInt(ctx, "id");
        var request = ctx.bodyAsClass(CaretakersRequest.class);
        var caretakers = Objects.requireNonNullElse(request.caretakers(), List.<Caretaker>of()).stream()
                .map(caretaker -> new FieldCare(
                        fieldId,
                        caretaker.groupId(),
                        Objects.requireNonNullElse(caretaker.access(), FieldCareAccess.READ)))
                .toList();
        ctx.json(care.replace(
                session.stationId(), fieldId, caretakers, session.user().permissions()));
    }

    @OpenApi(
            path = "/api/v1/groups/{id}/cared-fields",
            methods = HttpMethod.GET,
            summary = "The profile fields a member group looks after",
            tags = {"Member Groups"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = FieldCare[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void caredBy(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(care.caredBy(session.stationId(), pathInt(ctx, "id")));
    }

    /**
     * The groups that look after a field from now on.
     *
     * @param caretakers each group with how far it reaches; null or empty for none
     */
    public record CaretakersRequest(@Nullable List<Caretaker> caretakers) {}

    /**
     * One group looking after a field.
     *
     * @param groupId the group
     * @param access  how far it reaches; reading only where none is named
     */
    public record Caretaker(int groupId, @Nullable FieldCareAccess access) {}
}
