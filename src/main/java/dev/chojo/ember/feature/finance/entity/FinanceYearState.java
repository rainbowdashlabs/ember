/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Where one financial year of an account stands with its close: whether it is closed, and if not, what keeps it
 * from being closed.
 *
 * @param year            the financial year
 * @param start           its first day
 * @param end             the first day after it
 * @param over            whether its last day has passed at the station
 * @param closed          whether it is closed
 * @param closedAt        when it was closed, or null while open
 * @param closedBy        who closed it, or null while open or when unknown
 * @param countedCents    the balance counted when it was closed, or null
 * @param closingCents    what the bookings show the account held at its end
 * @param inboxInvoices   how many invoices of the year still wait in the inbox
 * @param earlierOpenYear an earlier year with bookings that is still open, or null
 * @param laterClosed     whether a later year is closed, which keeps this one from being reopened
 * @param reopenings      the times the year was opened again, the latest first
 */
public record FinanceYearState(
        int year,
        LocalDate start,
        LocalDate end,
        boolean over,
        boolean closed,
        @Nullable Instant closedAt,
        @Nullable String closedBy,
        @Nullable Long countedCents,
        long closingCents,
        int inboxInvoices,
        @Nullable Integer earlierOpenYear,
        boolean laterClosed,
        List<FinanceYearReopening> reopenings) {}
