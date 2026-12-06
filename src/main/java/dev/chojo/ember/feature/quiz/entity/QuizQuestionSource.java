/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import org.jspecify.annotations.Nullable;

/**
 * Where a question comes from: written by a person, or written by an AI and then checked by a person or not.
 *
 * <p>An AI question can be marked as checked and that mark can be taken back, but it never becomes a person's
 * question. A person's question becomes an AI question only when an AI rewrites it.
 */
public enum QuizQuestionSource {
    HUMAN,
    AI_GENERATED,
    AI_GENERATED_VERIFIED;

    /**
     * Whether this source was set by an AI, checked or not.
     */
    public boolean writtenByAi() {
        return this != HUMAN;
    }

    /**
     * Whether a person may change a question of this source to the given one by editing it: an AI question
     * between checked and unchecked, any question to what it already is.
     *
     * @param target the source asked for
     * @return true when the change is allowed
     */
    public boolean mayBecome(QuizQuestionSource target) {
        return this == target || writtenByAi() && target.writtenByAi();
    }

    /**
     * Reads a source as a file or another instance names it: a person's question when it names none or one this
     * version does not know.
     *
     * @param name the source's name, or null
     * @return the source it names, or {@link #HUMAN}
     */
    public static QuizQuestionSource readOrHuman(@Nullable String name) {
        if (name == null) return HUMAN;
        try {
            return valueOf(name.trim());
        } catch (IllegalArgumentException e) {
            return HUMAN;
        }
    }

    /**
     * The source a question is created with when the request names one: a person's or an unchecked AI
     * question. A checked AI question cannot be created, it is checked once it exists.
     *
     * @param requested the source the request names, or null
     * @return the source to create with
     */
    public static QuizQuestionSource forCreation(@Nullable QuizQuestionSource requested) {
        return requested == null || requested == HUMAN ? HUMAN : AI_GENERATED;
    }
}
