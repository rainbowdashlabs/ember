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
    /** Pay an open claim with the line, an invoice or dues, in full or in part. */
    SETTLE,
    /** Leave the line out; it is still recognised in later files. */
    IGNORE
}
