/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A question source of a test section as given: how many questions to draw from a catalog, and from which of its
 * categories; none drawing from the whole catalog.
 */
public record SourceEntry(int catalogId, List<Integer> categoryIds, int questionCount) {
    public SourceEntry(int catalogId, @Nullable List<Integer> categoryIds, int questionCount) {
        this.catalogId = catalogId;
        this.categoryIds = categoryIds == null ? List.of() : List.copyOf(categoryIds);
        this.questionCount = questionCount;
    }
}
