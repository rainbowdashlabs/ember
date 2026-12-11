/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.time.LocalDate;

/**
 * One year's period of a standing fee, a dues plan of its own, with the totals the plan list shows.
 *
 * @param planId       the plan
 * @param year         the year
 * @param dueOn        the day its dues are due
 * @param entryCount   how many members owe dues in it
 * @param openCount    how many of them have not paid in full and were not let go
 * @param paidCount    how many of them paid in full and were not let go
 * @param missingCents the least the members still owe together
 * @param paidCents    what was paid in it so far
 */
public record FinanceDuesPeriod(
        int planId,
        int year,
        LocalDate dueOn,
        int entryCount,
        int openCount,
        int paidCount,
        long missingCents,
        long paidCents) {

    /**
     * The period of a plan.
     *
     * @param plan the plan, a period of a fee
     * @return the period
     */
    public static FinanceDuesPeriod of(FinanceDuesPlan plan) {
        return new FinanceDuesPeriod(
                plan.id(),
                plan.year(),
                plan.dueOn(),
                plan.entryCount(),
                plan.openCount(),
                plan.paidCount(),
                plan.missingCents(),
                plan.paidCents());
    }
}
