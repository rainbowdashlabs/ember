/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** How an invoice came to the station, which its row marks. */
public enum InvoiceOrigin {
    /** A file put in by hand or received by mail. */
    UPLOADED,
    /** Issued here from a template with positions and a number. */
    ISSUED,
    /** Issued here for dues, billing the dues' claim. */
    DUES,
    /** The receipt of a reimbursement. */
    RECEIPT,
    /** Issued here to a partner station for the sign-ups of its members to an appointment. */
    COLLECTIVE
}
