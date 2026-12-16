/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Where a claim stands, read off its payments and whether it was let go. */
public enum ClaimState {
    /** Still a draft without amount or account. */
    DRAFT,
    /** Owed, with less paid than its amount. */
    OPEN,
    /** Its payments reach its amount. */
    SETTLED,
    /** Let go, whatever was paid on it. */
    RELEASED
}
