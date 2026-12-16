/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * A budget an appointment or event group may spend, one of its financial year, or a budget a procurement may be ordered
 * against, one of the financial year running today or a later one; either way one the person choosing owns or reads.
 *
 * @param budgetId       the budget
 * @param name           its own name, empty where it goes by its category
 * @param categoryName   the name of its category
 * @param accountName    the account and fund it is kept for, null for the whole organisation
 * @param sharesCategory whether another budget of the same year has the same category, so its use would not be the
 *                       appointment's or procurement's alone
 */
public record EventBudgetChoice(
        int budgetId,
        String name,
        String categoryName,
        @Nullable String accountName,
        boolean sharesCategory) {}
