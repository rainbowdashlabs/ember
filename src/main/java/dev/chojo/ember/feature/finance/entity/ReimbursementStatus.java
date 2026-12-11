/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * Where a reimbursement stands. While it runs, its receipt invoice and its assignment show it: in the inbox it is
 * submitted until whoever sorts reimbursements assigns it to an account and fund, and assigned from then on; open it
 * is approved, paid it is paid. So undoing the payment of the receipt brings the reimbursement back to approved by
 * itself. Once it ends without being paid, its outcome shows it.
 */
public enum ReimbursementStatus {
    /** Filed by the member and waiting to be sorted; the member may still change or withdraw it. */
    SUBMITTED,
    /**
     * Assigned to an account and fund and waiting for their bookkeepers to approve it; the member may still change or
     * withdraw it.
     */
    ASSIGNED,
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
     * @param outcome  how it ended, or null while it runs
     * @param receipt  the status of its receipt invoice, or null when the receipt is gone
     * @param assigned whether it is assigned to an account and fund
     * @return the status
     */
    public static ReimbursementStatus of(
            @Nullable ReimbursementOutcome outcome, @Nullable InvoiceStatus receipt, boolean assigned) {
        if (outcome == ReimbursementOutcome.REJECTED) return REJECTED;
        if (outcome == ReimbursementOutcome.WITHDRAWN) return WITHDRAWN;
        if (receipt == null) return WITHDRAWN;
        return ofReceipt(receipt, assigned);
    }

    /**
     * The status of a reimbursement forwarded to a partner station, whose receipt stays here as the member's copy while
     * the partner station handles it. While the partnership lasts, the partner station's last report shows where it
     * stands. Once the partnership ended, one the partner station approved or paid stays as it reported, and any other
     * goes back to sorting.
     *
     * @param outcome        how it ended, or null while it runs
     * @param receipt        the status of the member's copy of its receipt, or null when it is gone
     * @param remoteState    what the partner station last reported
     * @param partnerPresent whether the partnership still lasts
     * @return the status
     */
    public static ReimbursementStatus forwarded(
            @Nullable ReimbursementOutcome outcome,
            @Nullable InvoiceStatus receipt,
            ReimbursementStatus remoteState,
            boolean partnerPresent) {
        if (outcome == ReimbursementOutcome.REJECTED) return REJECTED;
        if (outcome == ReimbursementOutcome.WITHDRAWN || receipt == null) return WITHDRAWN;
        if (remoteState == APPROVED || remoteState == PAID) return remoteState;
        return partnerPresent ? ASSIGNED : SUBMITTED;
    }

    private static ReimbursementStatus ofReceipt(InvoiceStatus receipt, boolean assigned) {
        return switch (receipt) {
            case INBOX -> assigned ? ASSIGNED : SUBMITTED;
            case OPEN -> APPROVED;
            case CANCELLED -> REJECTED;
            case PAID -> PAID;
        };
    }
}
