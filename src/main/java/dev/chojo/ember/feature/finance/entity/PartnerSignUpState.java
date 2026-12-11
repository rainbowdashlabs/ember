/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * Where the fee of a partner station's member signed up for an appointment date stands, as the collective invoice to
 * the partner station shows it, without any amount.
 */
public enum PartnerSignUpState {
    /** On no collective invoice yet, or only on a cancelled one. */
    UNBILLED,
    /** On a collective invoice nothing is paid on yet. */
    OPEN,
    /** On a collective invoice paid in part. */
    PARTLY_PAID,
    /** On a collective invoice paid in full. */
    PAID,
    /** On a collective invoice, but signed off since, which the bookkeeper settles by hand. */
    WITHDRAWN;

    /**
     * Where a sign-up stands on its invoice.
     *
     * @param status    the invoice's status
     * @param paidCents what was paid on it
     * @param standing  whether the sign-up still stands
     * @return the state
     */
    public static PartnerSignUpState onInvoice(InvoiceStatus status, long paidCents, boolean standing) {
        if (status == InvoiceStatus.CANCELLED || status == InvoiceStatus.INBOX) return UNBILLED;
        if (!standing) return WITHDRAWN;
        if (status == InvoiceStatus.PAID) return PAID;
        return paidCents > 0 ? PARTLY_PAID : OPEN;
    }
}
