/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

/** What a lending price is charged for. */
public enum PriceUnit {
    /** Once for the whole loan, however long it runs. */
    PER_RENTAL,
    /** For every day of the loan. */
    PER_DAY,
    /** For every weekend the loan touches. */
    PER_WEEKEND,
    /** For every week the loan runs, a week begun counting in full. */
    PER_WEEK
}
