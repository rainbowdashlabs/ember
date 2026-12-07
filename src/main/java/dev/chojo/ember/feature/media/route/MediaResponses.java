/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.media.route;

import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.util.SafeContentDisposition;
import dev.chojo.ember.util.SafeInlineMime;
import io.javalin.http.Context;
import org.jspecify.annotations.Nullable;

/**
 * How a file of the media library is answered wherever an owner hands one over: inline where the type is safe to
 * show, as a download otherwise, under the name the owner shows it by.
 */
public final class MediaResponses {
    private MediaResponses() {}

    /**
     * Answers with the bytes of a file or of its picture.
     *
     * @param ctx      the request
     * @param content  the bytes and their type
     * @param fileName the name the file is saved under
     */
    public static void send(Context ctx, MediaContent content, String fileName) {
        String stored = content.contentType();
        ctx.contentType(SafeInlineMime.safeContentType(stored));
        ctx.header(
                "Content-Disposition",
                SafeContentDisposition.build(
                        SafeInlineMime.isInlineSafe(stored)
                                ? SafeContentDisposition.Disposition.INLINE
                                : SafeContentDisposition.Disposition.ATTACHMENT,
                        fileName));
        ctx.result(content.data());
    }

    /**
     * A width that is not a usable number is no width at all, rather than a refusal to answer.
     *
     * @param raw the width the request names, or null
     * @return the width, or null for the picture's own
     */
    public static @Nullable Integer parseOptionalWidth(@Nullable String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            int value = Integer.parseInt(raw.trim());
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
