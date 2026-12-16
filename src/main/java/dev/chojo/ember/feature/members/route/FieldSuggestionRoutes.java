/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.FileResponse;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.members.entity.FieldSuggestion;
import dev.chojo.ember.feature.members.entity.FieldSuggestionView;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.FieldSuggestionService;
import dev.chojo.ember.feature.members.service.StationMemberService;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * Suggested answers to read-only profile fields: the member and whoever acts for them suggest and take back, the
 * people who write the field approve or deny.
 *
 * <p>Every route is open to anybody signed in at the station; who may do what is the service's to decide, so a
 * reader who may not decide sees no suggestion rather than a refusal naming one.
 */
@Singleton
public class FieldSuggestionRoutes implements Routes {
    private final FieldSuggestionService suggestions;
    private final StationMemberService members;

    @Inject
    public FieldSuggestionRoutes(FieldSuggestionService suggestions, StationMemberService members) {
        this.suggestions = suggestions;
        this.members = members;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/station-members/{memberId}/field-suggestions", this::openOfMember, StationPermission.USER);
        routes.post(
                prefix + "/station-members/{memberId}/fields/{fieldId}/suggestion",
                this::suggest,
                StationPermission.USER);
        routes.delete(
                prefix + "/station-members/{memberId}/fields/{fieldId}/suggestion",
                this::withdraw,
                StationPermission.USER);
        routes.get(prefix + "/field-suggestions", this::decidable, StationPermission.USER);
        routes.post(prefix + "/field-suggestions/{id}/approve", this::approve, StationPermission.USER);
        routes.post(prefix + "/field-suggestions/{id}/deny", this::deny, StationPermission.USER);
        routes.get(prefix + "/field-suggestions/{id}/file", this::file, StationPermission.USER);
    }

    @OpenApi(
            path = "/api/v1/station-members/{memberId}/field-suggestions",
            methods = HttpMethod.GET,
            summary = "The open suggested answers of a member the caller reaches",
            description = "Every open suggestion for the member and whoever acts for them, the ones the caller"
                    + " decides for anybody else.",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FieldSuggestionView[].class)))
    private void openOfMember(Context ctx) {
        int memberId = pathInt(ctx, "memberId");
        requireOwnedMember(ctx, memberId);
        ctx.json(suggestions.openViewsOf(StationSession.from(ctx), memberId));
    }

    @OpenApi(
            path = "/api/v1/station-members/{memberId}/fields/{fieldId}/suggestion",
            methods = HttpMethod.POST,
            summary = "Suggest a new answer to a read-only field",
            description = "Multipart: `value` (the answer as the profile form sends one), optional `note` and"
                    + " optional `file`. Replaces the open suggestion for the same answer.",
            tags = {"Profile Fields"},
            pathParams = {
                @OpenApiParam(name = "memberId", type = Integer.class, required = true),
                @OpenApiParam(name = "fieldId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(type = "multipart/form-data")),
            responses = {
                @OpenApiResponse(status = "201"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void suggest(Context ctx) {
        int memberId = pathInt(ctx, "memberId");
        requireOwnedMember(ctx, memberId);
        String value = ctx.formParam("value");
        suggestions.suggest(
                StationSession.from(ctx),
                memberId,
                pathInt(ctx, "fieldId"),
                value == null ? "" : value,
                ctx.formParam("note"),
                ctx.uploadedFile("file"));
        ctx.status(HttpStatus.CREATED);
    }

    @OpenApi(
            path = "/api/v1/station-members/{memberId}/fields/{fieldId}/suggestion",
            methods = HttpMethod.DELETE,
            summary = "Take back the open suggested answer to a field",
            tags = {"Profile Fields"},
            pathParams = {
                @OpenApiParam(name = "memberId", type = Integer.class, required = true),
                @OpenApiParam(name = "fieldId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void withdraw(Context ctx) {
        int memberId = pathInt(ctx, "memberId");
        requireOwnedMember(ctx, memberId);
        suggestions.withdraw(StationSession.from(ctx), memberId, pathInt(ctx, "fieldId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/field-suggestions",
            methods = HttpMethod.GET,
            summary = "The open suggested answers the caller may decide",
            tags = {"Profile Fields"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FieldSuggestionView[].class)))
    private void decidable(Context ctx) {
        ctx.json(suggestions.decidableViews(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/field-suggestions/{id}/approve",
            methods = HttpMethod.POST,
            summary = "Approve a suggested answer; the answer takes the suggested value",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void approve(Context ctx) {
        suggestions.approve(StationSession.from(ctx), requireOpenHere(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/field-suggestions/{id}/deny",
            methods = HttpMethod.POST,
            summary = "Deny a suggested answer, with an optional reason the member is shown",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DenySuggestionRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void deny(Context ctx) {
        var request = ctx.bodyAsClass(DenySuggestionRequest.class);
        suggestions.deny(StationSession.from(ctx), requireOpenHere(ctx), request.reason());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/field-suggestions/{id}/file",
            methods = HttpMethod.GET,
            summary = "Download the document handed in with a suggested answer",
            tags = {"Profile Fields"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void file(Context ctx) {
        var document = suggestions
                .documentOf(StationSession.from(ctx), requireOpenHere(ctx))
                .orElseThrow(MemberRefusal.FIELD_SUGGESTION_NOT_OPEN::raise);
        FileResponse.send(ctx, document.file().mimeType(), document.file().fileName(), document.bytes());
    }

    /** The id of an open suggestion about a member of the caller's station, refusing any other as unknown. */
    private int requireOpenHere(Context ctx) {
        return requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), suggestions::findOpen, this::stationOf)
                .id();
    }

    private int stationOf(FieldSuggestion suggestion) {
        return members.findById(suggestion.memberId())
                .map(StationMember::stationId)
                .orElse(-1);
    }

    private StationMember requireOwnedMember(Context ctx, int memberId) {
        StationSession.from(ctx);
        return requireOwnedOrNotFound(ctx, memberId, members::findById, StationMember::stationId);
    }

    /**
     * @param reason why the suggestion is turned down, shown to the member; absent or blank for none
     */
    public record DenySuggestionRequest(@Nullable String reason) {}
}
