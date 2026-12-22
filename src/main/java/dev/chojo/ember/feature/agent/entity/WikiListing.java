/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * One level of the wiki as the member may see it.
 *
 * @param folders   the folders on this level
 * @param documents the documents on this level
 */
public record WikiListing(List<Folder> folders, List<Document> documents) {

    /**
     * A folder the member may open.
     *
     * @param id          its number at the station holding it
     * @param partner     the partner sharing it, or {@code null} for one of the station's own
     * @param stationName the name of that partner, or {@code null}
     * @param title       its name
     */
    public record Folder(
            int id, @Nullable UUID partner, @Nullable String stationName, String title) {}

    /**
     * A document the member may read.
     *
     * @param ref         how the agent names it
     * @param stationName the partner sharing it, or {@code null} for one of the station's own
     * @param title       its name
     * @param type        what kind of file it is
     */
    public record Document(WikiDocumentRef ref, @Nullable String stationName, String title, String type) {}
}
