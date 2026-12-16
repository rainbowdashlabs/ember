/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * The budget an appointment or an event group spends, as its reader sees it.
 *
 * @param budget         the budget with its plan, and its use where the reader may see it; null where none is chosen
 *                       or the reader does not see it
 * @param categoryName   the name of the budget's category, null with the budget
 * @param linked         whether a budget is chosen; told to whoever may choose one, to everybody else only with the
 *                       budget itself
 * @param fromGroup      whether it is the budget of the event group, which a part without one of its own spends
 * @param sharesCategory whether another budget of its year has the same category, so its use is not the appointment's
 *                       alone; false where the reader does not see the budget
 * @param mayChoose      whether the reader may choose the budget or remove it
 */
public record EventBudget(
        @Nullable BudgetView budget,
        @Nullable String categoryName,
        boolean linked,
        boolean fromGroup,
        boolean sharesCategory,
        boolean mayChoose) {}
