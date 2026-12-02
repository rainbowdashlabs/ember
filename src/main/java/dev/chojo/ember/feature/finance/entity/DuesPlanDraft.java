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
 * @param categoryId  the category of income the payments are booked on
 * @param name        what the plan is called
 * @param year        the year the dues are for
 * @param amountCents what a member owes, in euro cents
 * @param dueOn       the day the dues are due
 * @param rates       lower amounts for the members of some groups
 */
public record DuesPlanDraft(
        @Nullable Integer categoryId,
        @Nullable String name,
        int year,
        long amountCents,
        @Nullable LocalDate dueOn,
        @Nullable List<FinanceDuesRate> rates) {}
