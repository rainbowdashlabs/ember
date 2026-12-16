/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

/**
 * Something another part of the station still holds open for a member about to be marked former. None of them keeps
 * the member from leaving; they show what is left to settle.
 */
public enum LeavingPointKind {
    /** Amounts the member still owes or is owed. */
    OPEN_CLAIMS,
    /** Reimbursements of the member that still run; they can still be paid out after leaving. */
    RUNNING_REIMBURSEMENTS,
    /** An account nobody but the member keeps the books of. */
    SOLE_ACCOUNT_KEEPER,
    /** A fund nobody but the member keeps the books of on its own. */
    SOLE_FUND_KEEPER
}
