/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * What an account held and moved in one financial year.
 *
 * @param year          the financial year
 * @param start         its first day
 * @param end           the first day after it
 * @param openingCents  what the account held at the start of the year
 * @param incomeCents   the money that came in during the year, transfers left out
 * @param expenseCents  the money that went out during the year, as a positive sum, transfers left out
 * @param transferCents what transfers moved in and out during the year, in minus out
 * @param closingCents  what the account held at the end of the year, or today for the running year
 * @param balanceCents  what the account holds after every booking there is
 * @param closed        whether the year takes no more bookings: it is closed, or a later year is
 * @param openingOn           the day the account's books start, null when none was set
 * @param openingBalanceCents what the account held on that day
 */
public record AccountSummary(
        int year,
        LocalDate start,
        LocalDate end,
        long openingCents,
        long incomeCents,
        long expenseCents,
        long transferCents,
        long closingCents,
        long balanceCents,
        boolean closed,
        @Nullable LocalDate openingOn,
        long openingBalanceCents) {}
