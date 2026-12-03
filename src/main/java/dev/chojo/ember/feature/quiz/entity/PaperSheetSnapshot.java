/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * The questions of a printed sheet as they were when it was printed.
 *
 * <p>Every question keeps its config and points, so entering and grading a returned sheet follows what
 * was printed even after a question changes. The options, terms and pictures of a question were
 * shuffled with a random seeded from {@link #seed} and the question's number, so their printed order can
 * be told again exactly.
 *
 * @param seed      what the sheet's options were shuffled with
 * @param questions the questions in the order they are numbered on the sheet
 */
public record PaperSheetSnapshot(long seed, List<PrintedQuestion> questions) {

    /**
     * One question as printed.
     *
     * @param questionId  the question it was printed from
     * @param number      its number on the sheet
     * @param section     the title of the section it was printed in
     * @param type        its type
     * @param title       its title
     * @param description its description
     * @param points      what it was worth
     * @param imageUrl    its picture flag, which says whether its main picture was printed
     * @param config      its config as printed
     */
    public record PrintedQuestion(
            int questionId,
            int number,
            String section,
            QuizQuestionType type,
            String title,
            String description,
            double points,
            @Nullable String imageUrl,
            JsonNode config) {

        /** The config read as its type. */
        public QuestionConfig typedConfig() {
            return type.parseConfig(config.toString());
        }
    }
}
