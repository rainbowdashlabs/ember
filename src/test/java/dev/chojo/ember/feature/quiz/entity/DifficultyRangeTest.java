/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import dev.chojo.ember.api.refusal.RefusalResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A range admits every question without bounds and only rated questions inside its bounds otherwise. */
class DifficultyRangeTest {

    @Test
    void anOpenRangeAdmitsEverythingAndABoundOnlyRatedQuestionsInside() {
        assertTrue(DifficultyRange.ANY.admits(null));
        var upper = new DifficultyRange(null, 4);
        assertTrue(upper.admits(4));
        assertFalse(upper.admits(5));
        assertFalse(upper.admits(null));
        assertTrue(new DifficultyRange(3, null).admits(10));
    }

    @Test
    void aReversedOrOffScaleRangeIsRefused() {
        assertThrows(RefusalResponse.class, () -> new DifficultyRange(7, 2).checked());
        assertThrows(RefusalResponse.class, () -> new DifficultyRange(0, 2).checked());
    }
}
