/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A closed financial year of an account as the people who set up the finances see it for reopening: when and by
 * whom it was closed, without any of the account's money.
 *
 * @param year     the financial year, named after the calendar year it starts in
 * @param start    its first day
 * @param end      the first day after it
 * @param closedAt when it was closed
 * @param closedBy the name of the member who closed it, null when unknown or gone
 * @param latest   whether it is the latest closed year, the only one that can be reopened
 */
public record FinanceClosedYear(
        int year,
        LocalDate start,
        LocalDate end,
        Instant closedAt,
        @Nullable String closedBy,
        boolean latest) {}
