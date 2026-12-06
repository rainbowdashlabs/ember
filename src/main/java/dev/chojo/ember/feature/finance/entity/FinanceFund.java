/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A part of an account's money that belongs to one holder. Every account has at least one fund, and every booking on
 * it belongs to one fund. Its first fund, the one with the lowest id, takes the bookings that name none.
 *
 * @param id                  the fund
 * @param accountId           the account it is part of
 * @param holderId            the holder its money belongs to
 * @param name                its name, unique within the account
 * @param openingBalanceCents its share of the account's opening balance
 * @param archived            whether it takes no new bookings
 * @param createdAt           when it was set up
 */
public record FinanceFund(
        int id,
        int accountId,
        int holderId,
        String name,
        long openingBalanceCents,
        boolean archived,
        Instant createdAt) {

    /**
     * The name of a fund as it is shown beside its account: "account · fund", or the account's name alone for the fund
     * that carries it, such as an account's first fund, so no name is shown twice.
     *
     * @param accountName the account's name
     * @param fundName    the fund's name
     * @return the label
     */
    public static String labelOn(String accountName, String fundName) {
        return accountName.strip().equalsIgnoreCase(fundName.strip()) ? accountName : accountName + " · " + fundName;
    }

    /** Reads a fund row. */
    public static RowMapping<FinanceFund> map() {
        return row -> new FinanceFund(
                row.getInt("id"),
                row.getInt("account_id"),
                row.getInt("holder_id"),
                row.getString("name"),
                row.getLong("opening_balance_cents"),
                row.getBoolean("archived"),
                row.get("created_at", INSTANT_TIMESTAMP));
    }
}
