/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What a reader may do with an open item, or with one payment of it; the server refuses everything else. */
public enum ClaimAction {
    /** Pay on it, in full or in part. */
    PAY,
    /** Take one payment of it back, which removes its booking. */
    UNDO
}
