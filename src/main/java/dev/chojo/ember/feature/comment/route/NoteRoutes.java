/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.comment.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.CommentRefusal;
import dev.chojo.ember.feature.comment.entity.EntityNote;
import dev.chojo.ember.feature.comment.entity.NoteEntityType;
import dev.chojo.ember.feature.comment.entity.NoteVersion;
import dev.chojo.ember.feature.comment.service.NoteService;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventOwnership;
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

import java.time.Instant;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * HTTP route definitions for entity notes.
 * Provides endpoints for reading and updating notes with version history.
 *
 * <p>The routes serve several entity types with different permissions (notes on appointments and
 * event groups need {@code EVENT_EDIT} or the management of their category, item and member notes {@code
 * MEMBER_NOTES}), so the route gate admits every member and each handler narrows it per entity type.
 */
@SuppressWarnings("DefaultAnnotationParam")
@Singleton
public class NoteRoutes implements Routes {
    private final NoteService noteService;
    private final EventCrudService events;
    private final EventGroupService eventGroups;
    private final EventAuthority authority;

    @Inject
    public NoteRoutes(
            NoteService noteService, EventCrudService events, EventGroupService eventGroups, EventAuthority authority) {
        this.noteService = noteService;
        this.events = events;
        this.eventGroups = eventGroups;
        this.authority = authority;
    }

    private static StationPermission requiredPermission(NoteEntityType entityType) {
        return switch (entityType) {
            case EVENT, EVENT_GROUP -> StationPermission.EVENT_EDIT;
            case ITEM, MEMBER -> StationPermission.MEMBER_NOTES;
        };
    }

    /**
     * Refuses a note the caller may not keep. A note on an appointment or event group of the caller's station
     * is also kept by the managers of its category; one of another station or one that is gone is refused as
     * not theirs, the same as a note they lack the right for.
     */
    private void requireNoteAccess(StationSession session, NoteEntityType entityType, int entityId) {
        if (session.hasPermission(requiredPermission(entityType))) return;
        boolean managed =
                switch (entityType) {
                    case EVENT ->
                        EventOwnership.findAtStation(events, session.stationId(), entityId)
                                .map(event -> authority.mayManage(session, event))
                                .orElse(false);
                    case EVENT_GROUP ->
                        eventGroups
                                .findById(entityId)
                                .filter(group -> group.stationId() == session.stationId())
                                .map(group -> authority.mayManageGroup(session, group))
                                .orElse(false);
                    case ITEM, MEMBER -> false;
                };
        if (!managed) throw CommentRefusal.NOTES_NOT_YOURS.raise();
    }

    private NoteAccess resolveAccess(Context ctx) {
        var entityType = NoteEntityType.valueOf(ctx.pathParam("entityType").toUpperCase());
        int entityId = pathInt(ctx, "entityId");
        StationSession session = StationSession.from(ctx);
        requireNoteAccess(session, entityType, entityId);
        return new NoteAccess(entityType, entityId, session);
    }

    private record NoteAccess(NoteEntityType entityType, int entityId, StationSession session) {}

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/notes/{entityType}/{entityId}",
                this::getNote,
                StationPermission.USER,
                StationPermission.MEMBER_NOTES,
                StationPermission.EVENT_EDIT);
        routes.put(
                prefix + "/notes/{entityType}/{entityId}",
                this::updateNote,
                StationPermission.USER,
                StationPermission.MEMBER_NOTES,
                StationPermission.EVENT_EDIT);
        routes.get(
                prefix + "/notes/{entityType}/{entityId}/versions",
                this::listVersions,
                StationPermission.USER,
                StationPermission.MEMBER_NOTES,
                StationPermission.EVENT_EDIT);
    }

    @OpenApi(
            path = "/api/v1/notes/{entityType}/{entityId}",
            methods = HttpMethod.GET,
            summary = "Get a note for an entity",
            tags = {"Notes"},
            pathParams = {
                @OpenApiParam(name = "entityType", type = String.class, required = true),
                @OpenApiParam(name = "entityId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = NoteResponse.class)))
    private void getNote(Context ctx) {
        var access = resolveAccess(ctx);
        var note = noteService.findNote(
                access.entityType(), access.entityId(), access.session().stationId());
        if (note.isEmpty()) {
            ctx.json(new NoteResponse(null, access.entityType(), access.entityId(), "", null, null));
        } else {
            ctx.json(toResponse(note.get()));
        }
    }

    @OpenApi(
            path = "/api/v1/notes/{entityType}/{entityId}",
            methods = HttpMethod.PUT,
            summary = "Update a note for an entity",
            tags = {"Notes"},
            pathParams = {
                @OpenApiParam(name = "entityType", type = String.class, required = true),
                @OpenApiParam(name = "entityId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = UpdateNoteRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = NoteResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void updateNote(Context ctx) {
        var access = resolveAccess(ctx);
        var request = ctx.bodyAsClass(UpdateNoteRequest.class);
        if (request.content() == null) {
            throw CommentRefusal.NOTE_NEEDS_TEXT.raise();
        }
        var note = noteService.updateNote(
                access.entityType(),
                access.entityId(),
                access.session().stationId(),
                request.content(),
                access.session().member().id());
        ctx.json(toResponse(note));
    }

    @OpenApi(
            path = "/api/v1/notes/{entityType}/{entityId}/versions",
            methods = HttpMethod.GET,
            summary = "List version history for a note",
            tags = {"Notes"},
            pathParams = {
                @OpenApiParam(name = "entityType", type = String.class, required = true),
                @OpenApiParam(name = "entityId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = NoteVersionResponse[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void listVersions(Context ctx) {
        var access = resolveAccess(ctx);
        var note = noteService
                .findNote(
                        access.entityType(), access.entityId(), access.session().stationId())
                .orElseThrow(CommentRefusal.NOTE_NOT_HERE::raise);
        var versions = noteService.findVersions(note.id());
        ctx.json(versions.stream().map(this::toVersionResponse).toList());
    }

    private NoteResponse toResponse(EntityNote note) {
        return new NoteResponse(
                note.id(), note.entityType(), note.entityId(), note.content(), note.updatedBy(), note.updatedAt());
    }

    private NoteVersionResponse toVersionResponse(NoteVersion version) {
        return new NoteVersionResponse(
                version.id(), version.noteId(), version.diffPatch(), version.authorId(), version.createdAt());
    }

    /**
     * Request body for updating a note.
     */
    public record UpdateNoteRequest(String content) {}

    /**
     * API response representing a note.
     */
    public record NoteResponse(
            @Nullable Integer id,
            NoteEntityType entityType,
            int entityId,
            String content,
            @Nullable Integer updatedBy,
            @Nullable Instant updatedAt) {}

    /**
     * API response representing a note version.
     */
    public record NoteVersionResponse(int id, int noteId, String diffPatch, int authorId, Instant createdAt) {}
}
