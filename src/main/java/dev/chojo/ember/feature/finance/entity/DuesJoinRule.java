/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Whether a member who joins the payers of a standing fee after its due date pays in the year of joining. */
public enum DuesJoinRule {
    /** The due date cuts off: joining after it, the member pays from the next year on. */
    DUE_DATE_CUTS_OFF,
    /** The member pays in the year of joining, whenever in the year they join. */
    JOINING_YEAR
}
