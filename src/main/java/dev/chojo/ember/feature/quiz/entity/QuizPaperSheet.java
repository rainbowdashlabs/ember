/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * One printed sheet of a quiz test.
 *
 * @param id        the sheet's row id
 * @param testId    the test it was printed from
 * @param code      the code printed on it, which the entry page is reached by
 * @param memberId  the person it was printed for, null for a blank sheet
 * @param printedBy who printed it, null once that member is gone
 * @param printedAt when it was printed
 * @param snapshot  its questions as printed
 * @param attemptId the attempt its answers were entered as, null until then
 * @param voidedAt  when it was voided, null while it is valid
 */
public record QuizPaperSheet(
        int id,
        int testId,
        String code,
        @Nullable Integer memberId,
        @Nullable Integer printedBy,
        Instant printedAt,
        PaperSheetSnapshot snapshot,
        @Nullable Integer attemptId,
        @Nullable Instant voidedAt) {

    public static RowMapping<QuizPaperSheet> map() {
        return row -> new QuizPaperSheet(
                row.getInt("id"),
                row.getInt("test_id"),
                row.getString("code"),
                row.getObject("member_id", Integer.class),
                row.getObject("printed_by", Integer.class),
                row.get("printed_at", INSTANT_TIMESTAMP),
                Json.MAPPER.readValue(row.getString("snapshot"), PaperSheetSnapshot.class),
                row.getObject("attempt_id", Integer.class),
                row.get("voided_at", INSTANT_TIMESTAMP));
    }
}
