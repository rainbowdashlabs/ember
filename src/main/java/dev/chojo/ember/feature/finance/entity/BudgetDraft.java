/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.restriction.RestrictionAudience;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * A budget as somebody enters it.
 *
 * @param accountId      the account it is for, null for the whole station
 * @param parentId       the budget it is a part of, null for one of its own; ignored when a budget is changed
 * @param endsOn         the use-by date of a one-time budget, or the end of a recurring one
 * @param repeatInterval how often it is topped up, null for a one-time budget
 * @param owners         who owns it; nobody on a new budget and unchanged on a changed one when null
 */
public record BudgetDraft(
        int categoryId,
        @Nullable Integer accountId,
        @Nullable Integer parentId,
        @Nullable String name,
        long amountCents,
        @Nullable LocalDate startsOn,
        @Nullable LocalDate endsOn,
        @Nullable BudgetInterval repeatInterval,
        @Nullable RestrictionAudience owners) {}
