/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * A line of a lending request that is currently lent out (APPROVED or LENT status) from one
 * inventory of the owning station, once per piece set aside for it.
 *
 * @param requestingStationName who borrows: the borrowing station's name, or for a loan to a member or a guest the
 *                              name on the loan, which the service replaces by the member's current name
 * @param borrowerMemberId      the member a loan to a member is for, null for any other loan
 */
public record LentOutItem(
        int requestItemId,
        int requestId,
        @Nullable Integer itemId,
        int quantity,
        @Nullable Integer assignedItemId,
        String status,
        LocalDate dateFrom,
        LocalDate dateTo,
        String requestingStationName,
        @Nullable Integer borrowerMemberId) {
    public static RowMapping<LentOutItem> map() {
        return row -> new LentOutItem(
                row.getInt("request_item_id"),
                row.getInt("request_id"),
                row.getObject("item_id", Integer.class),
                row.getInt("quantity"),
                row.getObject("assigned_item_id", Integer.class),
                row.getString("status"),
                row.getObject("date_from", LocalDate.class),
                row.getObject("date_to", LocalDate.class),
                row.getString("requesting_station_name"),
                row.getObject("borrower_member_id", Integer.class));
    }

    /**
     * The same line under another borrower's name.
     *
     * @param name the name
     * @return the line
     */
    public LentOutItem named(String name) {
        return new LentOutItem(
                requestItemId,
                requestId,
                itemId,
                quantity,
                assignedItemId,
                status,
                dateFrom,
                dateTo,
                name,
                borrowerMemberId);
    }
}
