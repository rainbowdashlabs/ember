/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.knowledgebase.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.KnowledgeBaseRefusal;
import dev.chojo.ember.feature.knowledgebase.entity.KbAccessLevel;
import dev.chojo.ember.feature.knowledgebase.entity.KbFile;
import dev.chojo.ember.feature.knowledgebase.entity.KbFolder;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService.MemberAccess;
import io.javalin.http.Context;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * Station-ownership guards shared by the knowledge-base route classes. Every guard answers
 * {@code 404} when the entity is absent or owned by another station, so an id from one station
 * cannot expose its content, metadata, comments, or existence to another.
 */
public final class KbGuards {

    private KbGuards() {}

    /**
     * Loads a knowledge-base file and asserts it belongs to the caller's station.
     */
    public static KbFile requireOwnedFile(Context ctx, KnowledgeBaseService service, int fileId) {
        return requireOwnedOrNotFound(ctx, fileId, service::findFile, KbFile::stationId);
    }

    /**
     * Loads a knowledge-base folder and asserts it belongs to the caller's station.
     */
    public static KbFolder requireOwnedFolder(Context ctx, KnowledgeBaseService service, int folderId) {
        return requireOwnedOrNotFound(ctx, folderId, service::findFolder, KbFolder::stationId);
    }

    /**
     * Loads a knowledge-base file that is in the trash and asserts it belongs to the caller's
     * station. Answers {@code 404} for one that is still in use, so a trash action cannot be a
     * second way of reaching a live entry.
     */
    public static KbFile requireOwnedTrashedFile(Context ctx, KnowledgeBaseService service, int fileId) {
        return requireOwnedOrNotFound(ctx, fileId, service::findDeletedFile, KbFile::stationId);
    }

    /**
     * Loads a knowledge-base folder that is in the trash and asserts it belongs to the caller's
     * station.
     */
    public static KbFolder requireOwnedTrashedFolder(Context ctx, KnowledgeBaseService service, int folderId) {
        return requireOwnedOrNotFound(ctx, folderId, service::findDeletedFolder, KbFolder::stationId);
    }

    /**
     * What a member at a station may reach in its wiki, for work that runs outside a request, such as the AI agent
     * acting as the member who started it.
     *
     * @param session       the member and the permissions they had when the work started
     * @param accessService resolves the member's groups and grants
     */
    public static MemberAccess accessOf(StationSession session, KbAccessService accessService) {
        boolean canEdit = session.hasPermission(StationPermission.KNOWLEDGE_EDIT);
        boolean canManage = session.hasPermission(StationPermission.KNOWLEDGE_MANAGER);
        var member = session.member();
        return accessService.memberAccess(member.id(), member.userType(), canEdit, canManage);
    }

    /**
     * Reads the caller's access context, carrying the station-wide knowledge rights so the grant
     * resolution knows what they may do where the tree shows nothing.
     *
     * <p>A session with station rights but no member row of its own matches no audience, so it
     * carries no memberships rather than failing the request.
     */
    public static MemberAccess accessOf(Context ctx, KbAccessService accessService) {
        var session = UserSession.from(ctx);
        return StationSession.optional(session)
                .map(station -> accessOf(station, accessService))
                .orElseGet(() -> new MemberAccess(
                        0,
                        null,
                        List.of(),
                        List.of(),
                        session.hasPermission(StationPermission.KNOWLEDGE_EDIT),
                        session.hasPermission(StationPermission.KNOWLEDGE_MANAGER)));
    }

    /**
     * Asserts the caller holds at least {@code required} on a folder or file.
     *
     * <p>Answers {@code 404} rather than {@code 403}: the station already made that choice for
     * cross-station access, and the reasoning carries - a {@code 403} confirms the item exists.
     *
     * @param folderId the folder, or {@code null} when guarding a file
     * @param fileId   the file, or {@code null} when guarding a folder
     */
    public static void requireLevel(
            Context ctx,
            KbAccessService accessService,
            @Nullable Integer folderId,
            @Nullable Integer fileId,
            KbAccessLevel required) {
        var level = accessService.effectiveLevel(accessOf(ctx, accessService), folderId, fileId);
        if (!level.covers(required)) throw KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN.raise();
    }
}
