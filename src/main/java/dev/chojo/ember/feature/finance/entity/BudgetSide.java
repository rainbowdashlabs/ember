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
 * @param otherPartsCents what the parts the reader may not see set aside, which the reader sees as further parts; their
 *                        use is left out of {@code usedCents}
 */
public record BudgetSide(
        long plannedCents,
        long reservedCents,
        long freeCents,
        @Nullable Long usedCents,
        @Nullable Long leftCents,
        long otherPartsCents) {

    /**
     * One side of a budget whose parts the reader all sees.
     *
     * @param plannedCents  what the budget plans on this side
     * @param reservedCents what its parts set aside from it
     * @param freeCents     what is left after its parts
     * @param usedCents     what the bookings of it and its parts took, or null where withheld
     * @param leftCents     what is left of the plan after that use, or null where withheld
     */
    public BudgetSide(
            long plannedCents, long reservedCents, long freeCents, @Nullable Long usedCents, @Nullable Long leftCents) {
        this(plannedCents, reservedCents, freeCents, usedCents, leftCents, 0);
    }

    /** Spending or income. */
    public enum Kind {
        /** Money going out. */
        SPENDING,
        /** Money coming in. */
        INCOME
    }
}
