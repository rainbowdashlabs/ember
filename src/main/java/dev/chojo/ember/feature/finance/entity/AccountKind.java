/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What kind of place money sits in. */
public enum AccountKind {
    /** An account at a bank, with an IBAN. */
    BANK,
    /** A cash box kept at the station. */
    CASH,
    /** An account money only passes through, such as one for collected dues before they are passed on. */
    CLEARING
}
