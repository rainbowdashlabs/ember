/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What a run of the question agent works towards, checked when it was started and kept on the run's context for its
 * tools.
 *
 * @param catalogId          the catalog the questions are for, one of the station's own
 * @param catalogName        its name
 * @param catalogDescription its description
 * @param categoryId         the category the questions go into unless the agent picks another, or {@code null}
 * @param categories         the station's categories the agent may pick from
 * @param count              how many questions to propose
 * @param difficultyMin      the easiest level a question may have
 * @param difficultyMax      the hardest level a question may have
 * @param types              the types the person allowed, a hard limit
 * @param generalKnowledge   whether questions without a wiki source may be written from general knowledge
 * @param existingTitles     the titles the catalog already holds, which are not to be repeated
 * @param locale             the language the questions are written in
 */
public record QuestionBrief(
        int catalogId,
        String catalogName,
        String catalogDescription,
        @Nullable Integer categoryId,
        List<Category> categories,
        int count,
        int difficultyMin,
        int difficultyMax,
        List<QuizQuestionType> types,
        boolean generalKnowledge,
        List<String> existingTitles,
        String locale) {

    /**
     * A category of the station.
     *
     * @param id   its number
     * @param name its name
     */
    public record Category(int id, String name) {}
}
