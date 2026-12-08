/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

/** Who wrote a note on a quiz question: a member while training, or the AI when it checked the question. */
public enum QuizReportSource {
    MEMBER,
    AI
}
