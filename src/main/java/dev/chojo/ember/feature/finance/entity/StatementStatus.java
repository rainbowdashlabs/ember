/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Where the review of a statement stands. */
public enum StatementStatus {
    /** Lines still wait for review. */
    OPEN,
    /** Every line is confirmed. */
    DONE
}
