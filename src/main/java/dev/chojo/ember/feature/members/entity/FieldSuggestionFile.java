/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

/**
 * The document handed in with an open suggestion. The bytes are in the station's storage, keyed by the
 * suggestion.
 *
 * @param suggestionId the suggestion it belongs to
 * @param fileName     the name it arrived under
 * @param mimeType     the type it is kept as
 * @param sizeBytes    its size
 */
public record FieldSuggestionFile(int suggestionId, String fileName, String mimeType, long sizeBytes) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS = "suggestion_id, file_name, mime_type, size_bytes";

    public static RowMapping<FieldSuggestionFile> map() {
        return row -> new FieldSuggestionFile(
                row.getInt("suggestion_id"),
                row.getString("file_name"),
                row.getString("mime_type"),
                row.getLong("size_bytes"));
    }
}
