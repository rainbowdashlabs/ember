/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

/** How a member answered a question while training. */
public enum TrainingOutcome {
    RIGHT,
    PARTLY,
    WRONG;

    /**
     * The outcome of an answer that earned the given share of the question's points.
     *
     * @param share the points earned over the points possible, 0 to 1
     */
    public static TrainingOutcome ofShare(double share) {
        if (share >= 1 - 1e-9) return RIGHT;
        return share > 1e-9 ? PARTLY : WRONG;
    }
}
