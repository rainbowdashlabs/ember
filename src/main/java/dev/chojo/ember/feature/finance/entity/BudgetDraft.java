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
 */
public record BudgetDraft(
        int categoryId,
        @Nullable Integer accountId,
        @Nullable Integer parentId,
        @Nullable String name,
        @Nullable Integer year,
        long spendingCents,
        long incomeCents,
        @Nullable RestrictionAudience owners) {}
