/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.ZoneOffset;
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
    WAIVED,
    /** A fee is owed but not asked yet, so nothing is open or due; lists show no state for it. */
    NOT_ASKED;

    private static boolean notAskedYet(@Nullable LocalDate requestedFrom) {
        return requestedFrom != null && requestedFrom.isAfter(LocalDate.now(ZoneOffset.UTC));
    }

    /**
     * The state of a sign-up over its dues under the fees of one date. Open dues of a fee not asked yet make it not
     * asked, whatever else was paid, since nothing is due before it is asked.
     *
     * @param dues the member's dues under those fees, none left out
     * @return the state
     */
    public static SignUpPaymentState of(List<FinanceDuesEntry> dues) {
        if (dues.stream().allMatch(entry -> entry.status() == DuesStatus.WAIVED)) return WAIVED;
        if (dues.stream().anyMatch(entry -> entry.status() == DuesStatus.OPEN && notAskedYet(entry.requestedFrom()))) {
            return NOT_ASKED;
        }
        if (dues.stream().allMatch(entry -> entry.status() != DuesStatus.OPEN)) return PAID;
        if (dues.stream().anyMatch(entry -> entry.paidCents() > 0)) return PARTLY_PAID;
        return OPEN;
    }
}
