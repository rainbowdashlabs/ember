/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A note somebody left on a question while training, marking that something about it is wrong, out
 * of date or ambiguous.
 *
 * <p>The reporter's name travels with the note so whoever maintains the catalog can ask back. It is
 * resolved at read time from the member, as the station's screens name them, rather than copied, and stays empty for
 * a member who has since left.
 *
 * @param id           the note's own id, which is what acknowledging it refers to
 * @param questionId   the question the note is about
 * @param reporterName who wrote it, empty when that member is gone
 * @param note         what they said, in their own words
 * @param createdAt    when they said it
 * @param source       whether a member wrote it or an AI check found it
 * @param reportedBy   the member who wrote it, or {@code null} for an AI finding or a member who has left
 */
public record QuizQuestionReport(
        int id,
        int questionId,
        String reporterName,
        String note,
        Instant createdAt,
        QuizReportSource source,
        @Nullable Integer reportedBy) {

    public static RowMapping<QuizQuestionReport> map() {
        return row -> new QuizQuestionReport(
                row.getInt("id"),
                row.getInt("question_id"),
                "",
                row.getString("note"),
                row.get("created_at", INSTANT_TIMESTAMP),
                QuizReportSource.valueOf(row.getString("source")),
                row.getObject("reported_by", Integer.class));
    }

    /**
     * The same note under its reporter's name.
     *
     * @param name what the reporter is called, empty where nobody is known
     * @return the note
     */
    public QuizQuestionReport named(String name) {
        return new QuizQuestionReport(id, questionId, name, note, createdAt, source, reportedBy);
    }
}
