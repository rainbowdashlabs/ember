/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A closed financial year of an account.
 *
 * @param accountId    the account
 * @param year         the financial year
 * @param closedAt     when it was closed
 * @param closedBy     the member who closed it, or null when unknown or gone
 * @param countedCents the balance the bookkeeper counted at its end, or null for a year closed without one
 */
public record YearClosing(
        int accountId,
        int year,
        Instant closedAt,
        @Nullable Integer closedBy,
        @Nullable Long countedCents) {

    /** Reads a closed year row. */
    public static RowMapping<YearClosing> map() {
        return row -> new YearClosing(
                row.getInt("account_id"),
                row.getInt("year"),
                row.get("closed_at", INSTANT_TIMESTAMP),
                row.getObject("closed_by", Integer.class),
                row.getObject("counted_cents", Long.class));
    }
}
