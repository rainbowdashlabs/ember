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
 * A bank statement file read for one account.
 *
 * @param fileName    the name the file was uploaded under, empty when it had none
 * @param knownLines  how many lines of the file were left out because they were imported before
 * @param createdBy   the member who uploaded it, or null
 * @param completedAt when its last line was confirmed, null while it is open
 */
public record FinanceStatement(
        int id,
        int stationId,
        int accountId,
        String fileName,
        StatementFileFormat format,
        StatementStatus status,
        int knownLines,
        @Nullable Integer createdBy,
        Instant createdAt,
        @Nullable Instant completedAt) {

    /** Reads a statement row. */
    public static RowMapping<FinanceStatement> map() {
        return row -> new FinanceStatement(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("account_id"),
                row.getString("file_name"),
                row.getEnum("format", StatementFileFormat.class),
                row.getEnum("status", StatementStatus.class),
                row.getInt("known_lines"),
                row.getObject("created_by", Integer.class),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("completed_at", INSTANT_TIMESTAMP));
    }
}
