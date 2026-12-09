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
import java.util.ArrayList;
import java.util.List;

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
        @Nullable Instant aiProposedAt,
        @Nullable List<Boolean> aiParts) {

    /**
     * The answer without what an AI proposed for it, for the member who gave it: a proposal is the reviewer's aid
     * until a person decides.
     */
    public QuizTestAnswer withoutProposal() {
        return new QuizTestAnswer(
                id, attemptId, questionId, sectionId, answer, points, graded, position, null, null, false, null, null);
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
                row.get("ai_proposed_at", INSTANT_TIMESTAMP),
                partsOf(row.getString("ai_parts")));
    }

    /** The parts an AI found right, read from their stored form; null without such a proposal or when unreadable. */
    static @Nullable List<Boolean> partsOf(@Nullable String json) {
        if (json == null) return null;
        try {
            var node = Json.MAPPER.readTree(json);
            if (!node.isArray()) return null;
            var parts = new ArrayList<Boolean>();
            for (var part : node) parts.add(part.asBoolean());
            return parts;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
