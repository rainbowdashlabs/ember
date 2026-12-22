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
import java.util.UUID;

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
     * @param ref               the document as the agent named it
     * @param fileId            the station's own document, or {@code null} for a partner's
     * @param partnerStationUid the partner sharing it, or {@code null} for one of the station's own
     * @param partnerFileId     its number at the partner, or {@code null}
     * @param title             the document's title when it was read
     * @param version           the document's version when it was read, or {@code null} where none is known
     * @param stationName       the partner's name, or {@code null} for one of the station's own
     * @param excerpt           the passage as the model quoted it, with the entities of the page it read undone
     */
    public record Source(
            String ref,
            @Nullable Integer fileId,
            @Nullable UUID partnerStationUid,
            @Nullable Integer partnerFileId,
            String title,
            @Nullable Integer version,
            @Nullable String stationName,
            String excerpt) {

        /** A passage of a document the run read. */
        public static Source of(WikiDocument document, String excerpt) {
            var ref = document.ref();
            return new Source(
                    ref.text(),
                    ref.isShared() ? null : ref.fileId(),
                    ref.partner(),
                    ref.isShared() ? ref.fileId() : null,
                    document.title(),
                    document.version(),
                    document.stationName(),
                    excerpt);
        }
    }
}
