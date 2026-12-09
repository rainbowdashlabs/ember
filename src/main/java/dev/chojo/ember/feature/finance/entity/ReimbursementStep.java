/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** A step of a forwarded reimbursement one station tells the other. */
public enum ReimbursementStep {
    /** The station it was forwarded to approved it. */
    APPROVED,
    /** The station it was forwarded to paid it in full. */
    PAID,
    /** The station it was forwarded to took back the payment that paid it in full, so it waits for payment again. */
    UNPAID,
    /** The station it was forwarded to turned it down, with a reason for the member. */
    REJECTED,
    /** The station it was forwarded to gave it back for sorting, or stopped handling it before approving it. */
    RETURNED,
    /** The station it was filed with took it back, as when its member is deleted. */
    RECALLED
}
