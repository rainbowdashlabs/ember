/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What a bookkeeper decides for a statement line. */
public enum StatementAction {
    /** Make a booking from the line. */
    BOOK,
    /** Match the line to a booking already there. */
    LINK,
    /** Pay an open invoice with the line. */
    PAY,
    /** Pay open dues with the line, in full or in part. */
    DUES,
    /** Pay with the line what a partner station expects on the account, by the reference it carries. */
    EXPECTED,
    /** Leave the line out; it is still recognised in later files. */
    IGNORE
}
