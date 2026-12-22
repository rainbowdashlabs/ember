/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import org.jspecify.annotations.Nullable;

/**
 * What a run of the wiki writer drafts for, as the member chose it in the start dialog. The draft tool holds the run
 * to it: a new article goes into the folder, an update goes to the article.
 *
 * @param folderId  the folder a new article goes into, or {@code null} for the top of the wiki
 * @param fileId    the article to update, or {@code null} for a new one
 * @param fileTitle the title of the article to update, or {@code null} for a new one
 */
public record WikiBrief(
        @Nullable Integer folderId,
        @Nullable Integer fileId,
        @Nullable String fileTitle) {

    /** Whether the run updates an article rather than drafting a new one. */
    public boolean updates() {
        return fileId != null;
    }
}
