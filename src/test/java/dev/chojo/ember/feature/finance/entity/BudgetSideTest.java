/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * What is ordered against a side of a budget follows its use: withheld with the use, as for the people of a partner
 * station who do not reach the money, and nothing where the use is shown without orders.
 */
class BudgetSideTest {

    /** A side whose use is withheld withholds what is ordered as well. */
    @Test
    void orderedIsWithheldWithTheUse() {
        assertNull(new BudgetSide(1000, 0, 1000, null, null).orderedCents());
    }

    /** A side whose use is shown without any orders shows nothing ordered. */
    @Test
    void orderedIsNothingBesideAShownUse() {
        assertEquals(0L, new BudgetSide(1000, 0, 1000, 200L, 800L).orderedCents());
    }
}
