/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A right answer climbs a box, partly right stays, wrong falls back; each box waits longer before it is due. */
class TrainingProgressTest {
    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    @Test
    void theBoxesMoveAndWaitAsTheAnswersGo() {
        var first = TrainingProgress.first(1, 2, NOW);

        var right = first.after(TrainingOutcome.RIGHT, NOW);
        assertEquals(2, right.box());
        assertEquals(NOW.plus(Duration.ofDays(3)), right.dueAt());
        assertEquals(3, TrainingProgress.waitDays(right.box()));
        assertEquals(1, right.rightCount());

        var partly = right.after(TrainingOutcome.PARTLY, NOW);
        assertEquals(2, partly.box());
        assertEquals(1, partly.partlyCount());

        var wrong = partly.after(TrainingOutcome.WRONG, NOW);
        assertEquals(1, wrong.box());
        assertEquals(NOW, wrong.dueAt());
        assertEquals(1, wrong.wrongCount());
    }

    @Test
    void theLastBoxIsTheHighest() {
        var progress = TrainingProgress.first(1, 2, NOW);
        for (int i = 0; i < 8; i++) progress = progress.after(TrainingOutcome.RIGHT, NOW);

        assertEquals(TrainingProgress.LAST_BOX, progress.box());
        assertEquals(NOW.plus(Duration.ofDays(30)), progress.dueAt());
        assertEquals(30, TrainingProgress.waitDays(progress.box()));
    }

    @Test
    void theShareDecidesTheOutcome() {
        assertEquals(TrainingOutcome.RIGHT, TrainingOutcome.ofShare(1));
        assertEquals(TrainingOutcome.PARTLY, TrainingOutcome.ofShare(0.5));
        assertEquals(TrainingOutcome.WRONG, TrainingOutcome.ofShare(0));
    }
}
