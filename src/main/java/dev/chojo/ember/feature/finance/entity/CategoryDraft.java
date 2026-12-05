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
 * @param donation    whether its income is donations, which a category of spending never is
 * @param receiptKind what a donation receipt confirms for its income, a gift of money when left out
 */
public record CategoryDraft(
        @Nullable Integer parentId,
        @Nullable String name,
        @Nullable CategoryDirection direction,
        boolean donation,
        @Nullable ReceiptKind receiptKind) {

    /** A category that takes no donations. */
    public CategoryDraft(@Nullable Integer parentId, @Nullable String name, @Nullable CategoryDirection direction) {
        this(parentId, name, direction, false, null);
    }

    /** A category whose donations, if it takes any, are gifts of money. */
    public CategoryDraft(
            @Nullable Integer parentId,
            @Nullable String name,
            @Nullable CategoryDirection direction,
            boolean donation) {
        this(parentId, name, direction, donation, null);
    }
}
