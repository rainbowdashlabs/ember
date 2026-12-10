/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.LocalDate;

/**
 * A piece of the station out on a loan to one of its members, with the loan holding it.
 *
 * @param item    the piece
 * @param loanId  the loan
 * @param until   the last day of the loan
 * @param overdue whether that day has passed at the lending station
 */
public record MemberLoanEntry(InventoryItem item, int loanId, LocalDate until, boolean overdue) {
    /**
     * Creates a row mapping for database result set conversion.
     */
    public static RowMapping<MemberLoanEntry> map() {
        return row -> new MemberLoanEntry(
                InventoryItem.map().map(row),
                row.getInt("loan_id"),
                row.getObject("loan_until", LocalDate.class),
                row.getBoolean("loan_overdue"));
    }
}
