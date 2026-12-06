/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

/**
 * A dues plan as somebody enters it.
 *
 * @param categoryId   the category of income the payments are booked on
 * @param name         what the plan is called
 * @param year         the year the dues are for
 * @param amountCents  what a member owes, in euro cents
 * @param dueOn        the day the dues are due
 * @param rates        lower amounts for the members of some groups
 * @param membersRaise whether a member may set their own open dues higher than the plan asks of them
 * @param fundId       the fund of a split account the dues are paid into, or null for its first fund and on an
 *                     account that is not split
 */
public record DuesPlanDraft(
        @Nullable Integer categoryId,
        @Nullable String name,
        int year,
        long amountCents,
        @Nullable LocalDate dueOn,
        @Nullable List<FinanceDuesRate> rates,
        boolean membersRaise,
        @Nullable Integer fundId) {

    /**
     * A plan paid into an account's first fund, or into an account that is not split.
     *
     * @param categoryId   the category of income the payments are booked on
     * @param name         what the plan is called
     * @param year         the year the dues are for
     * @param amountCents  what a member owes, in euro cents
     * @param dueOn        the day the dues are due
     * @param rates        lower amounts for the members of some groups
     * @param membersRaise whether a member may set their own open dues higher than the plan asks of them
     */
    public DuesPlanDraft(
            @Nullable Integer categoryId,
            @Nullable String name,
            int year,
            long amountCents,
            @Nullable LocalDate dueOn,
            @Nullable List<FinanceDuesRate> rates,
            boolean membersRaise) {
        this(categoryId, name, year, amountCents, dueOn, rates, membersRaise, null);
    }

    /**
     * A plan whose members pay what it asks of them and no more by their own choice.
     *
     * @param categoryId  the category of income the payments are booked on
     * @param name        what the plan is called
     * @param year        the year the dues are for
     * @param amountCents what a member owes, in euro cents
     * @param dueOn       the day the dues are due
     * @param rates       lower amounts for the members of some groups
     */
    public DuesPlanDraft(
            @Nullable Integer categoryId,
            @Nullable String name,
            int year,
            long amountCents,
            @Nullable LocalDate dueOn,
            @Nullable List<FinanceDuesRate> rates) {
        this(categoryId, name, year, amountCents, dueOn, rates, false);
    }
}
