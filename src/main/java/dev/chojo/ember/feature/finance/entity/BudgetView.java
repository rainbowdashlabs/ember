/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.restriction.RestrictionAudience;
import org.jspecify.annotations.Nullable;

/**
 * A budget with what it holds today and what the reader may do with it.
 *
 * @param accountName   the name of the account it is for, null for the whole station
 * @param period        the period running today, null before its start and after its end
 * @param reservedCents what its parts running today set aside from it
 * @param freeCents     what is left of its amount after its running parts, zero when it does not run today
 * @param usedCents     what the bookings counted against it took in its running period: spending for an expense
 *                      budget, income for an income budget, each net of what went the other way; zero when it does
 *                      not run today, null when the reader may not see it: a budget kept for an account they
 *                      do not read, or any budget for a reader of no account, unless the station opens its budgets
 *                      to its members and the reader may read the budget plan
 * @param leftCents     what is left of its amount after its running parts and its use, below zero when used beyond
 *                      it; zero when it does not run today, null whenever the use is withheld
 * @param owners        who owns it; shown to finance managers and its owners, empty for everybody else
 * @param mayChange     whether the reader may change or remove it: a finance manager, or an owner of a budget
 *                      above it
 * @param maySplit      whether the reader may split it into parts: a finance manager, or an owner of it or of a
 *                      budget above it
 */
public record BudgetView(
        FinanceBudget budget,
        @Nullable String accountName,
        @Nullable BudgetPeriod period,
        long reservedCents,
        long freeCents,
        @Nullable Long usedCents,
        @Nullable Long leftCents,
        RestrictionAudience owners,
        boolean mayChange,
        boolean maySplit) {}
