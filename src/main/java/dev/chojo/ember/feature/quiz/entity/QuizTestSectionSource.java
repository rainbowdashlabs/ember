/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A question source of a test section.
 *
 * @param minDifficulty the lowest difficulty of the questions it draws, none when absent
 * @param maxDifficulty the highest difficulty of the questions it draws, none when absent
 */
public record QuizTestSectionSource(
        int id,
        int sectionId,
        int catalogId,
        List<Integer> categoryIds,
        int questionCount,
        @Nullable Integer minDifficulty,
        @Nullable Integer maxDifficulty) {

    /** The range of difficulty the source draws from. */
    public DifficultyRange difficultyRange() {
        return new DifficultyRange(minDifficulty, maxDifficulty);
    }

    public static RowMapping<QuizTestSectionSource> map() {
        return row -> new QuizTestSectionSource(
                row.getInt("id"),
                row.getInt("section_id"),
                row.getInt("catalog_id"),
                List.of((Integer[]) row.getArray("category_ids").getArray()),
                row.getInt("question_count"),
                row.getObject("min_difficulty", Integer.class),
                row.getObject("max_difficulty", Integer.class));
    }
}
