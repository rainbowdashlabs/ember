/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Why a member cannot draw a donation receipt for the donations of one holder and year right now. */
public enum FinanceReceiptBlocker {
    /** Every donation of that year is confirmed already. */
    NOTHING_TO_CONFIRM,
    /** The holder no longer issues donation receipts; the receipts it issued stay at hand. */
    RECEIPTS_NOT_ALLOWED,
    /** The holder's exemption notice is more than five years old today; a newer one is needed. */
    EXEMPTION_EXPIRED,
    /** The holder has no receipt template in use for receipts members draw themselves. */
    TEMPLATE_MISSING,
    /** Values the receipt template uses are empty, such as the holder's tax number or signatory. */
    VALUES_MISSING,
    /** No profile field is set for the address in the finance settings. */
    ADDRESS_FIELDS_NOT_SET,
    /** Every profile field the address is read from is empty for the donor. */
    ADDRESS_MISSING
}
