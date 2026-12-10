/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

/**
 * Where a station books the invoices of its loans.
 *
 * @param stationId  the station
 * @param accountId  the finance account the invoices are booked on
 * @param fundId     the fund of that account, whose holder issues the invoices
 * @param categoryId the income category the invoices are booked under
 */
public record LendingInvoicing(int stationId, int accountId, int fundId, int categoryId) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS = "station_id, account_id, fund_id, category_id";

    /** Reads one row. */
    public static RowMapping<LendingInvoicing> map() {
        return row -> new LendingInvoicing(
                row.getInt("station_id"), row.getInt("account_id"), row.getInt("fund_id"), row.getInt("category_id"));
    }
}
