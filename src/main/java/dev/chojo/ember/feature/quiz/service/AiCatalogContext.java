/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.DifficultyRange;

/**
 * What the AI learns about the catalog it writes for: its name and description as context, the difficulty its
 * range its questions aim at and the language its prompts are written in.
 *
 * @param name        the catalog's name
 * @param description the catalog's description, empty when it has none
 * @param difficulty  the range of levels from 1 to 10 the questions aim at, open when none is given
 * @param locale      the language of the prompt templates, {@code de} or {@code en}
 */
public record AiCatalogContext(String name, String description, DifficultyRange difficulty, String locale) {
    public AiCatalogContext {
        if (difficulty == null) difficulty = DifficultyRange.ANY;
    }
}
