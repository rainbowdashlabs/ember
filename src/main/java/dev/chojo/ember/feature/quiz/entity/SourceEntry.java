/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A question source of a test section as given: how many questions to draw from a catalog, from which of its
 * categories (none drawing from the whole catalog) and from which range of difficulty.
 */
public record SourceEntry(
        int catalogId,
        List<Integer> categoryIds,
        int questionCount,
        @Nullable Integer minDifficulty,
        @Nullable Integer maxDifficulty) {
    public SourceEntry {
        categoryIds = categoryIds == null ? List.of() : List.copyOf(categoryIds);
    }

    /** A source drawing questions of any difficulty. */
    public SourceEntry(int catalogId, @Nullable List<Integer> categoryIds, int questionCount) {
        this(catalogId, categoryIds != null ? categoryIds : List.of(), questionCount, null, null);
    }

    /** The range of difficulty the source draws from. */
    public DifficultyRange difficultyRange() {
        return new DifficultyRange(minDifficulty, maxDifficulty);
    }
}
