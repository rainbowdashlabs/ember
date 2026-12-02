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
 * A place money of a station sits in: a bank account, a cash box or a clearing account.
 *
 * @param openToMembers whether every member of the station reads it as a viewer
 */
public record FinanceAccount(
        int id,
        int stationId,
        int holderId,
        String name,
        AccountKind kind,
        @Nullable String iban,
        @Nullable String bic,
        @Nullable String bankName,
        boolean archived,
        boolean openToMembers,
        Instant createdAt) {

    /** Reads an account row. */
    public static RowMapping<FinanceAccount> map() {
        return row -> new FinanceAccount(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("holder_id"),
                row.getString("name"),
                row.getEnum("kind", AccountKind.class),
                row.getString("iban"),
                row.getString("bic"),
                row.getString("bank_name"),
                row.getBoolean("archived"),
                row.getBoolean("open_to_members"),
                row.get("created_at", INSTANT_TIMESTAMP));
    }
}
