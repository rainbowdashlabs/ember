/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import org.jspecify.annotations.Nullable;

/**
 * What the AI learns about the catalog it writes for: its name and description as context, the difficulty its
 * questions aim at and the language its prompts are written in.
 *
 * @param name        the catalog's name
 * @param description the catalog's description, empty when it has none
 * @param difficulty  the level from 1 to 10 the questions aim at, or {@code null} when none is given
 * @param locale      the language of the prompt templates, {@code de} or {@code en}
 */
public record AiCatalogContext(
        String name, String description, @Nullable Integer difficulty, String locale) {}
