/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What a reader may do with a booking, as its row offers it; the server refuses everything else. */
public enum BookingAction {
    /** Change it, or both sides of a transfer. */
    EDIT,
    /** Remove it, or both sides of a transfer. */
    DELETE,
    /** Move it to another fund of its account. */
    MOVE,
    /** Confirm the donation with a donation receipt. */
    ISSUE_RECEIPT
}
