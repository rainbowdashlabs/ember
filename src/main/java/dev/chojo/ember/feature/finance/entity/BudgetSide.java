/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * One side of a budget, its spending or its income, with what its parts set aside and what the bookings of its
 * year took, its parts' bookings included.
 *
 * @param plannedCents  what the budget plans on this side
 * @param reservedCents what its parts set aside from it
 * @param freeCents     what is left after its parts
 * @param usedCents     what the bookings counted against it and against every part below it took within its year:
 *                      for spending the money that went out, for income the money that came in, each net of what
 *                      went the other way on a category taking money one way only; null when the reader may not see
 *                      it
 * @param leftCents     what is left of the plan after that use, below zero when used beyond it; null whenever the use
 *                      is withheld
 */
public record BudgetSide(
        long plannedCents,
        long reservedCents,
        long freeCents,
        @Nullable Long usedCents,
        @Nullable Long leftCents) {

    /** Spending or income. */
    public enum Kind {
        /** Money going out. */
        SPENDING,
        /** Money coming in. */
        INCOME
    }
}
