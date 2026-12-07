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
 * A person's attempt at a quiz test, with whether its answers were entered from a paper sheet.
 */
public record QuizTestAttempt(
        int id,
        int testId,
        int memberId,
        AttemptStatus status,
        Instant startedAt,
        @Nullable Instant submittedAt,
        @Nullable Instant gradedAt,
        @Nullable Integer gradedBy,
        double totalPoints,
        double maxPoints,
        boolean onPaper,
        int backgroundCount,
        boolean linkBound) {

    public static RowMapping<QuizTestAttempt> map() {
        return row -> new QuizTestAttempt(
                row.getInt("id"),
                row.getInt("test_id"),
                row.getInt("member_id"),
                row.getEnum("status", AttemptStatus.class),
                row.get("started_at", INSTANT_TIMESTAMP),
                row.get("submitted_at", INSTANT_TIMESTAMP),
                row.get("graded_at", INSTANT_TIMESTAMP),
                row.getObject("graded_by", Integer.class),
                row.getDouble("total_points"),
                row.getDouble("max_points"),
                row.getBoolean("on_paper"),
                row.getInt("background_count"),
                row.getBoolean("link_bound"));
    }
}
