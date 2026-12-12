/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.api;

import dev.chojo.ember.api.refusal.StationRefusal;
import io.javalin.http.UploadedFile;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * What a logo upload has to be before its bytes are read: there, at most {@value #MAX_SIZE} bytes, and of a raster
 * kind. The same for a station's logo and for the logo of a federation group.
 */
public final class LogoUploads {
    /** The most a logo may weigh. */
    public static final long MAX_SIZE = 2 * 1024 * 1024;

    private static final Set<String> TAKEN = Set.of("image/png", "image/jpeg", "image/webp", "image/gif");

    private LogoUploads() {}

    /**
     * The uploaded logo, refused when it is missing, too large or of a kind not taken.
     *
     * @param file the file the form sent, or {@code null} where it sent none
     * @return the file
     */
    public static UploadedFile require(@Nullable UploadedFile file) {
        if (file == null) throw StationRefusal.LOGO_UPLOAD_MISSING_FILE.raise();
        if (file.size() > MAX_SIZE) throw StationRefusal.LOGO_TOO_LARGE.raise();
        if (!TAKEN.contains(file.contentType())) throw StationRefusal.LOGO_KIND_NOT_TAKEN.raise();
        return file;
    }
}
