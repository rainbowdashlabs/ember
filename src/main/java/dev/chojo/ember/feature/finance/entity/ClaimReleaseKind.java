/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Why a claim was let go. */
public enum ClaimReleaseKind {
    /** Let go by hand. */
    WAIVED,
    /** The member is no longer signed up for the appointment the dues follow. */
    UNREGISTERED,
    /** The member left the payers of the standing fee. */
    LEFT,
    /** Cancelled as an invoice. */
    CANCELLED,
    /** The partnership the claim came from ended. */
    PARTNER_ENDED
}
