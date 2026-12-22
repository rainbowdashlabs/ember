/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import org.jspecify.annotations.Nullable;

/**
 * A wiki document the member may read, with its text as the agent reads it.
 *
 * @param ref         how the agent names it
 * @param title       its name
 * @param path        the folders it stands in, {@code /} for the top; empty for a partner's document
 * @param type        what kind of file it is
 * @param stationName the partner sharing it, or {@code null} for one of the station's own
 * @param version     its current version, or {@code null} where none is known, as for a partner's document
 * @param text        its text, with members named only by their initials; blank when it has no readable text
 */
public record WikiDocument(
        WikiDocumentRef ref,
        String title,
        String path,
        KbFileType type,
        @Nullable String stationName,
        @Nullable Integer version,
        String text) {}
