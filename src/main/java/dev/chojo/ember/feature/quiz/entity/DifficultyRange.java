/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import dev.chojo.ember.api.refusal.QuizRefusal;
import org.jspecify.annotations.Nullable;

/**
 * A range of difficulty questions are drawn from. Either bound may be absent; with no bound at all every question
 * fits, with one set only rated questions inside it do.
 *
 * @param min the lowest level, 1 to 10, none when absent
 * @param max the highest level, 1 to 10, none when absent
 */
public record DifficultyRange(
        @Nullable Integer min, @Nullable Integer max) {
    public static final DifficultyRange ANY = new DifficultyRange(null, null);

    /** The range of one level, or no range for none. */
    public static DifficultyRange level(@Nullable Integer level) {
        return new DifficultyRange(level, level);
    }

    /** Whether both bounds lie on the scale, or are absent, and stand in order. */
    public boolean fitsScale() {
        return AiDifficulty.fits(min) && AiDifficulty.fits(max) && (min == null || max == null || min <= max);
    }

    /** Whether no bound is set. */
    public boolean open() {
        return min == null && max == null;
    }

    /**
     * A range a catalog can hold: none, or both bounds on the scale and in order. One bound alone counts as that one
     * level.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when a bound lies outside the scale or the lower one is
     *                                                     above the upper one
     */
    public DifficultyRange closed() {
        var range = min == null ? level(max) : max == null ? level(min) : this;
        return range.checked();
    }

    /**
     * A range whose bounds lie on the scale and in order.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when a bound lies outside the scale or the lower one is
     *                                                     above the upper one
     */
    public DifficultyRange checked() {
        AiDifficulty.checked(min);
        AiDifficulty.checked(max);
        if (min != null && max != null && min > max) throw QuizRefusal.QUIZ_DIFFICULTY_RANGE_REVERSED.raise();
        return this;
    }

    /** Whether a question of the given level is drawn. */
    public boolean admits(@Nullable Integer difficulty) {
        if (min == null && max == null) return true;
        if (difficulty == null) return false;
        return (min == null || difficulty >= min) && (max == null || difficulty <= max);
    }
}
