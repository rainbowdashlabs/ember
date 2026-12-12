/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A message on a loan of any kind, as this instance stores it.
 *
 * <p>The message partners exchange ({@link dev.chojo.ember.feature.federation.entity.LendingMessage}) is
 * part of the federation contract and always names a station. A loan to a member or a guest also holds
 * messages the borrower wrote, which name no station, so they are read through this record and never
 * through the contract's.
 *
 * @param senderKind       who wrote it
 * @param senderStationUid the station that wrote it, or {@code null} for a message of the borrower
 * @param senderMemberId   the member who wrote it, or {@code null} for a system message, a guest or a
 *                         member since deleted
 */
public record LoanMessage(
        int id,
        int requestId,
        SenderKind senderKind,
        @Nullable UUID senderStationUid,
        @Nullable Integer senderMemberId,
        String message,
        boolean isSystem,
        Instant createdAt) {

    public static RowMapping<LoanMessage> map() {
        return row -> new LoanMessage(
                row.getInt("id"),
                row.getInt("request_id"),
                row.getEnum("sender_kind", SenderKind.class),
                row.get("sender_station_uid", StandardValueConverter.UUID_STRING),
                row.getObject("sender_member_id", Integer.class),
                row.getString("message"),
                row.getBoolean("is_system"),
                row.get("created_at", INSTANT_TIMESTAMP));
    }
}
