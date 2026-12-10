/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * The segments of the codes stations type to find each other, such as pairing and group codes: each value is
 * URL-safe Base64 without padding. For the identifiers and host names these codes carry, that holds no hyphen,
 * which is what the segments are joined with.
 */
public final class CodeSegments {
    private CodeSegments() {}

    /**
     * One value as a code segment.
     *
     * @param text the value
     * @return the segment
     */
    public static String encode(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * The value a code segment holds.
     *
     * @param segment the segment
     * @return the value
     * @throws IllegalArgumentException when the segment is no URL-safe Base64
     */
    public static String decode(String segment) {
        return new String(Base64.getUrlDecoder().decode(segment), StandardCharsets.UTF_8);
    }
}
