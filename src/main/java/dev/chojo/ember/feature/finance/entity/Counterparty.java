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
 * Somebody outside the station money goes to or comes from: a supplier, a donor, the district office.
 * Members are not kept here; their bank details are their own.
 *
 * @param iban the IBAN in its electronic form, null when none is known
 */
public record Counterparty(
        int id,
        int stationId,
        String name,
        @Nullable String iban,
        @Nullable String bic,
        String address,
        @Nullable String email,
        String note,
        boolean archived,
        Instant createdAt) {

    /** Reads a counterparty row. */
    public static RowMapping<Counterparty> map() {
        return row -> new Counterparty(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getString("name"),
                row.getString("iban"),
                row.getString("bic"),
                row.getString("address"),
                row.getString("email"),
                row.getString("note"),
                row.getBoolean("archived"),
                row.get("created_at", INSTANT_TIMESTAMP));
    }
}
