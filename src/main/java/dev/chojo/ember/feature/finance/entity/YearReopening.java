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
 * A closed financial year that was opened again.
 *
 * @param year       the financial year
 * @param closedAt   when it had been closed
 * @param closedBy   the member who had closed it, or null
 * @param reopenedAt when it was reopened
 * @param reopenedBy the member who reopened it, or null
 * @param reason     why it was reopened
 */
public record YearReopening(
        int year,
        Instant closedAt,
        @Nullable Integer closedBy,
        Instant reopenedAt,
        @Nullable Integer reopenedBy,
        String reason) {

    /** Reads a reopening row. */
    public static RowMapping<YearReopening> map() {
        return row -> new YearReopening(
                row.getInt("year"),
                row.get("closed_at", INSTANT_TIMESTAMP),
                row.getObject("closed_by", Integer.class),
                row.get("reopened_at", INSTANT_TIMESTAMP),
                row.getObject("reopened_by", Integer.class),
                row.getString("reason"));
    }
}
