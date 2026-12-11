/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Which budget an appointment or event group names, and when it takes place, which decides its financial year.
 *
 * @param id            the appointment or the event group
 * @param stationId     the station it belongs to
 * @param budgetId      the budget it names itself, null for none
 * @param groupBudgetId the budget of the event group an appointment is a part of, null for none and for a group
 * @param startsAt      when the appointment starts, or the first part of the group; null for a group without parts
 */
public record EventBudgetLink(
        int id,
        int stationId,
        @Nullable Integer budgetId,
        @Nullable Integer groupBudgetId,
        @Nullable Instant startsAt) {

    /**
     * The same appointment or group naming another budget of its own.
     *
     * @param budget the budget, null for none
     * @return the link
     */
    public EventBudgetLink withBudget(@Nullable Integer budget) {
        return new EventBudgetLink(id, stationId, budget, groupBudgetId, startsAt);
    }
}
