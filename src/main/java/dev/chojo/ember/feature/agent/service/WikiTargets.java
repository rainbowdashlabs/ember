/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.feature.content.entity.ContentMode;
import dev.chojo.ember.feature.knowledgebase.entity.KbAccessLevel;
import dev.chojo.ember.feature.knowledgebase.entity.KbFile;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KbGuards;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

/**
 * Where a member may have the wiki writer put an article: a folder they may write in, or a plain markdown article they
 * may write to. Checked when the run starts, so it does not draft for nothing, and again when the member confirms the
 * draft, with the permissions they hold then, the same way the wiki's own routes check it.
 */
@Singleton
public class WikiTargets {
    private final KnowledgeBaseService wiki;
    private final KbAccessService access;

    @Inject
    public WikiTargets(KnowledgeBaseService wiki, KbAccessService access) {
        this.wiki = wiki;
        this.access = access;
    }

    /**
     * Checks that a new article may go into a folder.
     *
     * @param folderId the folder, or {@code null} for the top of the wiki, which the right to edit it is enough for
     * @return the folder's name, or {@code null} for the top
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_WIKI_NEEDS_EDIT_RIGHT} without
     *                                                     the right to edit the wiki,
     *                                                     {@link AgentRefusal#AGENT_WIKI_TARGET_NOT_HERE} for a
     *                                                     folder that is not the station's or not writable
     */
    public @Nullable String folder(StationSession session, @Nullable Integer folderId) {
        requireEditor(session);
        if (folderId == null) return null;
        var folder = wiki.findFolder(folderId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(AgentRefusal.AGENT_WIKI_TARGET_NOT_HERE::raise);
        requireWrite(session, folderId, null);
        return folder.name();
    }

    /**
     * Checks that an article may be updated.
     *
     * @return the article
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_WIKI_NEEDS_EDIT_RIGHT} without
     *                                                     the right to edit the wiki,
     *                                                     {@link AgentRefusal#AGENT_WIKI_TARGET_NOT_HERE} for an
     *                                                     article that is not the station's or not writable,
     *                                                     {@link AgentRefusal#AGENT_WIKI_ARTICLE_NOT_PLAIN} for one
     *                                                     built from blocks or a file that is no article
     */
    public KbFile article(StationSession session, int fileId) {
        requireEditor(session);
        var file = wiki.findFile(fileId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(AgentRefusal.AGENT_WIKI_TARGET_NOT_HERE::raise);
        requireWrite(session, null, fileId);
        if (file.fileType() != KbFileType.MARKDOWN || file.contentMode() == ContentMode.RICH) {
            throw AgentRefusal.AGENT_WIKI_ARTICLE_NOT_PLAIN.raise();
        }
        return file;
    }

    private static void requireEditor(StationSession session) {
        if (!session.hasPermission(StationPermission.KNOWLEDGE_EDIT)) {
            throw AgentRefusal.AGENT_WIKI_NEEDS_EDIT_RIGHT.raise();
        }
    }

    private void requireWrite(StationSession session, @Nullable Integer folderId, @Nullable Integer fileId) {
        var level = access.effectiveLevel(KbGuards.accessOf(session, access), folderId, fileId);
        if (!level.covers(KbAccessLevel.WRITE)) throw AgentRefusal.AGENT_WIKI_TARGET_NOT_HERE.raise();
    }
}
