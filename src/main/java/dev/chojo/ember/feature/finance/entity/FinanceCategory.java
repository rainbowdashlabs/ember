/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

/**
 * What money of a station is for.
 *
 * @param parentId the category this one sits below, null for a top-level one
 * @param archived whether it is no longer offered for new bookings
 * @param donation whether its income is donations, for which a donation receipt is offered
 */
public record FinanceCategory(
        int id,
        int stationId,
        @Nullable Integer parentId,
        String name,
        CategoryDirection direction,
        boolean archived,
        boolean donation) {

    /** A category that takes no donations. */
    public FinanceCategory(
            int id,
            int stationId,
            @Nullable Integer parentId,
            String name,
            CategoryDirection direction,
            boolean archived) {
        this(id, stationId, parentId, name, direction, archived, false);
    }

    /** Reads a category row. */
    public static RowMapping<FinanceCategory> map() {
        return row -> new FinanceCategory(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getObject("parent_id", Integer.class),
                row.getString("name"),
                row.getEnum("direction", CategoryDirection.class),
                row.getBoolean("archived"),
                row.getBoolean("donation"));
    }
}
