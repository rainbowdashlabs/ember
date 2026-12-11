/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

/**
 * What one member gave one holder in one calendar year, in categories for donation receipts.
 *
 * @param holderId         the holder the money went to
 * @param year             the calendar year it came in
 * @param totalCents       all of it, in euro cents
 * @param unconfirmedCents the part no receipt confirms yet, in euro cents
 */
public record FinanceDonationTotal(int holderId, int year, long totalCents, long unconfirmedCents) {

    /** Reads a row of a member's donations per holder and year. */
    public static RowMapping<FinanceDonationTotal> map() {
        return row -> new FinanceDonationTotal(
                row.getInt("holder_id"),
                row.getInt("year"),
                row.getLong("total_cents"),
                row.getLong("unconfirmed_cents"));
    }
}
