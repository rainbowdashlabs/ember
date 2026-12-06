/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.jspecify.annotations.Nullable;

/** Text as a request hands it in: possibly missing, possibly padded. */
public final class Texts {
    private Texts() {}

    /**
     * The text without leading and trailing blanks, an empty text where there is none.
     *
     * @param value the text, or null
     * @return the text stripped, never null
     */
    public static String strip(@Nullable String value) {
        return value == null ? "" : value.strip();
    }

    /**
     * The text without leading and trailing blanks, or null where nothing is left.
     *
     * @param value the text, or null
     * @return the text stripped, or null for a missing or blank one
     */
    public static @Nullable String strippedOrNull(@Nullable String value) {
        String stripped = strip(value);
        return stripped.isEmpty() ? null : stripped;
    }
}
