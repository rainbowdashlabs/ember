/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.util.List;

public record QuizTestSectionSource(
        int id, int sectionId, int catalogId, List<Integer> categoryIds, int questionCount) {

    public static RowMapping<QuizTestSectionSource> map() {
        return row -> new QuizTestSectionSource(
                row.getInt("id"),
                row.getInt("section_id"),
                row.getInt("catalog_id"),
                List.of((Integer[]) row.getArray("category_ids").getArray()),
                row.getInt("question_count"));
    }
}
