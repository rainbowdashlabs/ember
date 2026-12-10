/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.List;

/** How far a sign-up paid the fees of its appointment date, as the organisers see it, without any amount. */
public enum SignUpPaymentState {
    /** Every fee is paid in full, or let go. */
    PAID,
    /** Something is paid, but not everything. */
    PARTLY_PAID,
    /** Nothing is paid yet. */
    OPEN,
    /** Every fee was let go. */
    WAIVED;

    /**
     * The state of a sign-up over its dues under the fees of one date.
     *
     * @param dues the member's dues under those fees, none left out
     * @return the state
     */
    public static SignUpPaymentState of(List<FinanceDuesEntry> dues) {
        if (dues.stream().allMatch(entry -> entry.status() == DuesStatus.WAIVED)) return WAIVED;
        if (dues.stream().allMatch(entry -> entry.status() != DuesStatus.OPEN)) return PAID;
        if (dues.stream().anyMatch(entry -> entry.paidCents() > 0)) return PARTLY_PAID;
        return OPEN;
    }
}
