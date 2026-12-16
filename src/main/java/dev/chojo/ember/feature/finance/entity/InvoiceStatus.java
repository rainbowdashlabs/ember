/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Where an invoice stands. */
public enum InvoiceStatus {
    /** Arrived and not checked yet; its account, amount and category may still be missing. */
    INBOX,
    /** Checked and waiting for payment. */
    OPEN,
    /** Settled by a booking. */
    PAID,
    /** Not paid on purpose, such as a duplicate or one replaced by a credit note. */
    CANCELLED
}
