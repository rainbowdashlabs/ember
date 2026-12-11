/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What a reader may do with one member's dues, as its row offers it; the server refuses everything else. */
public enum DuesEntryAction {
    /** Pay on them, in full or in part. */
    PAY,
    /** Issue an invoice for them. */
    ISSUE_INVOICE,
    /** Change what is owed. */
    CHANGE_AMOUNT,
    /** Let them go, whatever was paid so far. */
    RELEASE,
    /** Owe dues let go again. */
    REOPEN,
    /** Remove them, while nothing was paid or billed and no standing fee decides who pays. */
    REMOVE
}
