/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import org.jspecify.annotations.Nullable;

/**
 * A wiki document a search found.
 *
 * @param ref         how the agent names it
 * @param title       its name
 * @param path        the folders it stands in; empty for a partner's document
 * @param type        what kind of file it is
 * @param stationName the partner sharing it, or {@code null} for one of the station's own
 * @param snippet     the passage that matched, as plain text
 */
public record WikiHit(
        WikiDocumentRef ref,
        String title,
        String path,
        String type,
        @Nullable String stationName,
        String snippet) {}
