/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What a donation receipt confirms for the income of a category, as the official form distinguishes it. */
public enum ReceiptKind {
    /** A gift of money. */
    DONATION,
    /** A membership fee paid to a charitable association. */
    MEMBERSHIP_FEE
}
