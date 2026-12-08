/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The catalog detail counts the questions per category, so a test source can offer only categories with some. */
class QuizCatalogRoutesTest {

    private static QuizQuestion question(int id, Integer categoryId) {
        return new QuizQuestion(
                id,
                1,
                categoryId,
                QuizQuestionType.TRUE_FALSE,
                "Frage " + id,
                "",
                null,
                1,
                true,
                new QuestionConfig.TrueFalse(true),
                id,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    @Test
    void countsTheQuestionsOfEachCategoryAndSkipsThoseWithout() {
        var counts = QuizCatalogRoutes.categoryCounts(
                List.of(question(1, 4), question(2, 4), question(3, 5), question(4, null)));

        assertEquals(Map.of("4", 2, "5", 1), counts);
    }

    @Test
    void countsTheQuestionsOfEachCategoryAndLevelTogether() {
        var rated = question(5, 4).withContent("Frage", new QuestionConfig.TrueFalse(true));
        var levels = QuizCatalogRoutes.questionLevels(List.of(question(1, 4), question(2, 4), question(3, null)));

        assertEquals(
                List.of(
                        new QuizCatalogRoutes.QuestionLevelCount(4, null, 2),
                        new QuizCatalogRoutes.QuestionLevelCount(null, null, 1)),
                levels);
        assertEquals(
                1, QuizCatalogRoutes.questionLevels(List.of(rated)).getFirst().count());
    }
}
