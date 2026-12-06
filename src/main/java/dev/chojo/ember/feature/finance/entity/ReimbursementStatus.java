/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * Where a reimbursement stands. While it runs, its receipt invoice shows it: in the inbox it is submitted, open it
 * is approved, paid it is paid. So undoing the payment of the receipt brings the reimbursement back to approved
 * by itself. Once it ends without being paid, its outcome shows it.
 */
public enum ReimbursementStatus {
    /** Filed by the member and waiting for a bookkeeper; the member may still change or withdraw it. */
    SUBMITTED,
    /** Approved by a bookkeeper and waiting to be paid. */
    APPROVED,
    /** Paid out; its receipt is a paid invoice. */
    PAID,
    /** Turned down by a bookkeeper. */
    REJECTED,
    /** Taken back by the member. */
    WITHDRAWN;

    /**
     * The status of a reimbursement.
     *
     * @param outcome how it ended, or null while it runs
     * @param receipt the status of its receipt invoice, or null when the receipt is gone
     * @return the status
     */
    public static ReimbursementStatus of(@Nullable ReimbursementOutcome outcome, @Nullable InvoiceStatus receipt) {
        if (outcome == ReimbursementOutcome.REJECTED) return REJECTED;
        if (outcome == ReimbursementOutcome.WITHDRAWN) return WITHDRAWN;
        if (receipt == null) return WITHDRAWN;
        return switch (receipt) {
            case INBOX -> SUBMITTED;
            case OPEN -> APPROVED;
            case CANCELLED -> REJECTED;
            case PAID -> PAID;
        };
    }
}
