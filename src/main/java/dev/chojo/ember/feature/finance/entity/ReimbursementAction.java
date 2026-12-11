/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What a reader may do with a reimbursement, as its row offers it; the server refuses everything else. */
public enum ReimbursementAction {
    /** Assign it to an account and fund, or to another one while it is not approved. */
    ASSIGN,
    /** Approve it on the account it is assigned to. */
    APPROVE,
    /** Turn it down with a reason. */
    REJECT,
    /** Take an assigned one back to sorting. */
    RETURN,
    /** Pay an approved one. */
    PAY,
    /** Change one of the reader's own while it is not approved. */
    EDIT,
    /** Withdraw one of the reader's own while it is not approved. */
    WITHDRAW
}
