/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A wiki passage a question rests on, as the question keeps it. One of the station's own documents carries its
 * file id until the document is deleted; one a partner shares carries the partner and its number there. Either way
 * the title and the passage stay.
 *
 * @param fileId            the station's own document, or {@code null} for a partner's or a deleted one
 * @param partnerStationUid the partner sharing the document, or {@code null} for one of the station's own
 * @param partnerFileId     the document's number at the partner, or {@code null}
 * @param title             the document's title when the question was written
 * @param version           the document's version then, or {@code null} where none is known
 * @param stationName       the partner's name, or {@code null} for one of the station's own
 * @param excerpt           the passage
 */
public record QuizSourceRef(
        @Nullable Integer fileId,
        @Nullable UUID partnerStationUid,
        @Nullable Integer partnerFileId,
        String title,
        @Nullable Integer version,
        @Nullable String stationName,
        String excerpt) {

    public static RowMapping<QuizSourceRef> map() {
        return row -> new QuizSourceRef(
                row.getObject("kb_file_id", Integer.class),
                row.getObject("partner_station_uid", UUID.class),
                row.getObject("partner_file_id", Integer.class),
                row.getString("document_title"),
                row.getObject("file_version", Integer.class),
                row.getString("station_name"),
                row.getString("excerpt"));
    }

    /** Whether a partner shares the document rather than the station holding it itself. */
    public boolean shared() {
        return partnerStationUid != null;
    }
}
