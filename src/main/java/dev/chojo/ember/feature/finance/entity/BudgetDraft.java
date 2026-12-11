/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.restriction.RestrictionAudience;
import org.jspecify.annotations.Nullable;

/**
 * A budget as somebody enters it.
 *
 * @param accountId     the account it is for, null for the whole station
 * @param parentId      the budget it is a part of, null for one of its own; ignored when a budget is changed
 * @param year          the financial year; a part takes its parent's, whatever is entered
 * @param spendingCents the money planned to go out, zero for income only
 * @param incomeCents   the income expected, zero for spending only
 * @param owners        who owns it; nobody on a new budget and unchanged on a changed one when null
 * @param fundId        the fund of the account it is kept for, or null for the whole account
 */
public record BudgetDraft(
        int categoryId,
        @Nullable Integer accountId,
        @Nullable Integer parentId,
        @Nullable String name,
        @Nullable Integer year,
        long spendingCents,
        long incomeCents,
        @Nullable RestrictionAudience owners,
        @Nullable Integer fundId) {

    /**
     * A budget for a whole account, or for no account.
     *
     * @param categoryId    what it is for
     * @param accountId     the account it is for, null for the whole station
     * @param parentId      the budget it is a part of, null for one of its own
     * @param name          what it is for beyond its category
     * @param year          the financial year
     * @param spendingCents the money planned to go out
     * @param incomeCents   the income expected
     * @param owners        who owns it, or null
     */
    public BudgetDraft(
            int categoryId,
            @Nullable Integer accountId,
            @Nullable Integer parentId,
            @Nullable String name,
            @Nullable Integer year,
            long spendingCents,
            long incomeCents,
            @Nullable RestrictionAudience owners) {
        this(categoryId, accountId, parentId, name, year, spendingCents, incomeCents, owners, null);
    }
}
