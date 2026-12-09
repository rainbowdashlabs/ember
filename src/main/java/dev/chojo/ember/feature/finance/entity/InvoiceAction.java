/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What a reader may do with an invoice, as its page offers it; the server refuses everything else. */
public enum InvoiceAction {
    /** Change what is known about it. */
    EDIT,
    /** Let it out of the inbox onto an account the reader keeps the books of. */
    APPROVE,
    /** Pay it, in full or in part. */
    PAY,
    /** Cancel it while it is open. */
    CANCEL,
    /** Take a cancelled invoice back into the open ones. */
    REOPEN,
    /** Remove it with its file; one with a payment only once it is past its retention. */
    DELETE,
    /** Mail the document it was issued as, while it is not cancelled. */
    SEND
}
