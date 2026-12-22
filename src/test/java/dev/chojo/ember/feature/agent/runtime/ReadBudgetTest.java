/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReadBudgetTest {

    @Test
    void aReadGetsAtMostOnePage() {
        var budget = new ReadBudget(1000, 300);

        assertEquals(300, budget.take(500));
        assertFalse(budget.exhausted());
    }

    @Test
    void aReadGetsWhatIsLeftAndMarksTheBudgetUsedUp() {
        var budget = new ReadBudget(500, 300);
        budget.take(300);

        assertEquals(200, budget.take(300));
        assertTrue(budget.exhausted());
        assertEquals(0, budget.take(10));
    }

    @Test
    void aReadThatFitsDoesNotUseTheBudgetUp() {
        var budget = new ReadBudget(300, 300);

        assertEquals(300, budget.take(300));
        assertFalse(budget.exhausted());
    }

    @Test
    void theLimitsMakeTheBudget() {
        var budget = new AgentLimits(10, 2000, 1500, Duration.ofMinutes(1)).newReadBudget();

        assertEquals(1500, budget.pageCharacters());
        assertEquals(1500, budget.take(5000));
        assertEquals(500, budget.take(5000));
    }
}
