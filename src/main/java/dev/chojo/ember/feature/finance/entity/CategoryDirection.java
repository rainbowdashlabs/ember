/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Which money a category takes. */
public enum CategoryDirection {
    /** Money coming in, such as dues or donations. */
    INCOME,
    /** Money going out, such as gear or repairs. */
    EXPENSE,
    /** Both, such as a festival that costs and earns. A budget on it plans the spending. */
    BOTH
}
