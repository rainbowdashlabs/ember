/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What became of a confirmed statement line. */
public enum StatementOutcome {
    /** A booking was made from it. */
    BOOKED,
    /** It was matched to a booking that was already there. */
    LINKED,
    /** It paid an invoice, whose payment is its booking. */
    PAID,
    /** It paid dues, in full or in part; the payment is its booking. */
    DUES,
    /** It paid what a partner station expects on the account; the payment is its booking, reported to the partner. */
    EXPECTED,
    /** It was left out on purpose. */
    IGNORED
}
