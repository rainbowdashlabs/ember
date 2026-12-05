/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.restriction.RestrictionAudience;
import org.jspecify.annotations.Nullable;

/**
 * A budget with what it holds in its year and what the reader may do with it.
 *
 * @param accountName the name of the account it is for, null for the whole station
 * @param year        its financial year with the days it covers
 * @param spending    its spending side; the use is null when the reader may not see it: a budget kept for an
 *                    account they do not read, or any budget for a reader of no account, unless the station opens
 *                    its budgets to its members and the reader may read the budget plan
 * @param income      its income side, the use withheld alike
 * @param owners      who owns it; shown to finance managers and its owners, empty for everybody else
 * @param mayChange   whether the reader may change or remove it: a finance manager, or an owner of a budget
 *                    above it
 * @param maySplit    whether the reader may split it into parts: a finance manager, or an owner of it or of a
 *                    budget above it
 */
public record BudgetView(
        FinanceBudget budget,
        @Nullable String accountName,
        FinancialYear year,
        BudgetSide spending,
        BudgetSide income,
        RestrictionAudience owners,
        boolean mayChange,
        boolean maySplit) {}
