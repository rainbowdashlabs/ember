/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

/**
 * A source as the question keeps it, with the document it still names behind the link it shows.
 *
 * @param source       the source as a reader sees it: a document in the wiki's trash has no file id, so nothing links
 *                     to a page that cannot open it
 * @param storedFileId the station's own document while it exists, in the trash or not; {@code null} for a partner's
 *                     or one deleted for good
 */
public record StoredQuizSource(
        QuizSourceRef source, @Nullable Integer storedFileId) {

    public static RowMapping<StoredQuizSource> map() {
        var source = QuizSourceRef.map();
        return row -> new StoredQuizSource(source.map(row), row.getObject("stored_file_id", Integer.class));
    }
}
