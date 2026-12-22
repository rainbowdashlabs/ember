/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * A question the agent proposes for review, as the trace keeps it and the review shows it. Nothing is saved as a
 * question until a person accepts it.
 *
 * @param type             its type
 * @param title            its question text
 * @param config           its config, checked against the type
 * @param difficulty       its level on the scale of 1 to 10
 * @param categoryId       the category it goes into, or {@code null}
 * @param sources          the wiki passages it rests on
 * @param generalKnowledge whether it was written from general knowledge, without a source
 */
public record ProposedQuestion(
        QuizQuestionType type,
        String title,
        JsonNode config,
        int difficulty,
        @Nullable Integer categoryId,
        List<Source> sources,
        boolean generalKnowledge) {

    /**
     * A wiki passage a proposed question rests on.
     *
     * @param ref         the document as the agent named it
     * @param title       the document's title when it was read
     * @param version     the document's version when it was read, or {@code null} where none is known
     * @param stationName the partner sharing it, or {@code null} for one of the station's own
     * @param excerpt     the passage, as the document holds it
     */
    public record Source(
            String ref,
            String title,
            @Nullable Integer version,
            @Nullable String stationName,
            String excerpt) {}
}
