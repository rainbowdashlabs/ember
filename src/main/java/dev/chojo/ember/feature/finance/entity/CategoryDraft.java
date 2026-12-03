/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * A category as somebody enters it.
 *
 * @param donation whether its income is donations, which a category of spending never is
 */
public record CategoryDraft(
        @Nullable Integer parentId,
        @Nullable String name,
        @Nullable CategoryDirection direction,
        boolean donation) {

    /** A category that takes no donations. */
    public CategoryDraft(@Nullable Integer parentId, @Nullable String name, @Nullable CategoryDirection direction) {
        this(parentId, name, direction, false);
    }
}
