/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What the quick search found in the finances, which also decides where a hit opens. */
public enum FinanceSearchKind {
    /** An invoice, found by its number or the payment reference of its claim; opens the invoice. */
    INVOICE,
    /** Dues of a member, found by their payment reference; opens the dues plan. */
    DUES,
    /** A partner station's dues kept here as a copy, found by their payment reference; opens the account. */
    PARTNER_DUES,
    /** A booking, found by its number; opens the account at that booking. */
    BOOKING,
    /** A donation receipt, found by its number; opens the issued documents. */
    RECEIPT
}
