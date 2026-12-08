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

public record QuizTestAnswer(
        int id,
        int attemptId,
        int questionId,
        @Nullable Integer sectionId,
        String answer,
        @Nullable Double points,
        boolean graded,
        int position,
        @Nullable Double aiPoints,
        @Nullable String aiReason,
        boolean aiBeyondSamples,
        @Nullable Instant aiProposedAt) {

    /**
     * The answer without what an AI proposed for it, for the member who gave it: a proposal is the reviewer's aid
     * until a person decides.
     */
    public QuizTestAnswer withoutProposal() {
        return new QuizTestAnswer(
                id, attemptId, questionId, sectionId, answer, points, graded, position, null, null, false, null);
    }

    public static RowMapping<QuizTestAnswer> map() {
        return row -> new QuizTestAnswer(
                row.getInt("id"),
                row.getInt("attempt_id"),
                row.getInt("question_id"),
                row.getObject("section_id", Integer.class),
                row.getString("answer"),
                row.getObject("points") != null ? row.getDouble("points") : null,
                row.getBoolean("graded"),
                row.getInt("position"),
                row.getObject("ai_points") != null ? row.getDouble("ai_points") : null,
                row.getString("ai_reason"),
                row.getBoolean("ai_beyond_samples"),
                row.get("ai_proposed_at", INSTANT_TIMESTAMP));
    }
}
