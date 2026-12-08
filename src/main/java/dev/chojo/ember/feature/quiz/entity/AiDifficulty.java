/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import dev.chojo.ember.api.refusal.QuizRefusal;
import org.jspecify.annotations.Nullable;

/**
 * How hard the questions of a catalog, or a single question, are meant to be: 1 is close to general knowledge, 10
 * an expert with five years of experience. The AI is told the level when it writes or changes questions.
 */
public final class AiDifficulty {
    public static final int LOWEST = 1;
    public static final int HIGHEST = 10;

    private AiDifficulty() {}

    /**
     * The difficulty as given, refused when it lies outside the scale.
     *
     * @param difficulty the level, or {@code null} for none
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the level lies outside 1 to 10
     */
    public static @Nullable Integer checked(@Nullable Integer difficulty) {
        if (!fits(difficulty)) throw QuizRefusal.QUIZ_DIFFICULTY_OUT_OF_RANGE.raise();
        return difficulty;
    }

    /** Whether the difficulty is none or a level of the scale. */
    public static boolean fits(@Nullable Integer difficulty) {
        return difficulty == null || (difficulty >= LOWEST && difficulty <= HIGHEST);
    }
}
