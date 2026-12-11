/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Which way the money of a claim moves. */
public enum ClaimDirection {
    /** Somebody owes the station; a payment books money in. */
    RECEIVABLE,
    /** The station owes somebody; a payment books money out. */
    PAYABLE
}
