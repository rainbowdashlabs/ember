/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Who owns a claim, which decides where it is paid and taken back besides the claim lists. */
public enum ClaimKind {
    /** An invoice, received or sent, a reimbursement's receipt among them. */
    INVOICE,
    /** A member's dues. */
    DUES,
    /** The dues a partner station collects on an account here. */
    PARTNER
}
