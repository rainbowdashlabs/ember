/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * Dues a partner station collects on an account of this station: the reference its member pays with and the amount,
 * nothing about the member. A payment arriving with the reference is booked here and reported back.
 *
 * @param id               the expected payment
 * @param partnerId        this station's partner row of the collecting station
 * @param partnerStationUid the collecting station
 * @param partnerName      the collecting station's name as last known, or null
 * @param accountId        the account the dues are paid into
 * @param fundId           the fund they are paid into, or null on an account that is not split
 * @param categoryId       the category the payments are booked on
 * @param remotePlanId     the plan at the collecting station
 * @param remoteEntryId    the dues entry at the collecting station
 * @param planName         the plan's name at the collecting station
 * @param reference        the reference the member pays with
 * @param amountCents      what the member owes
 * @param purpose          what the member writes on the transfer
 * @param open             whether payments are still expected
 * @param paidCents        what was booked against it so far
 * @param bookingIds       the bookings that took it, the earliest first
 */
public record FinanceExpectedPayment(
        int id,
        int partnerId,
        UUID partnerStationUid,
        @Nullable String partnerName,
        int accountId,
        @Nullable Integer fundId,
        int categoryId,
        int remotePlanId,
        int remoteEntryId,
        String planName,
        String reference,
        long amountCents,
        String purpose,
        boolean open,
        long paidCents,
        List<Integer> bookingIds) {

    /** Reads an expected payment joined with its partner and the sum of its bookings. */
    public static RowMapping<FinanceExpectedPayment> map() {
        return row -> new FinanceExpectedPayment(
                row.getInt("id"),
                row.getInt("partner_id"),
                row.get("partner_station_id", UUID_STRING),
                row.getString("partner_station_name"),
                row.getInt("account_id"),
                row.getObject("fund_id", Integer.class),
                row.getInt("category_id"),
                row.getInt("remote_plan_id"),
                row.getInt("remote_entry_id"),
                row.getString("plan_name"),
                row.getString("reference"),
                row.getLong("amount_cents"),
                row.getString("purpose"),
                row.getBoolean("open"),
                row.getLong("paid_cents"),
                List.of((Integer[]) row.getArray("booking_ids").getArray()));
    }

    /**
     * What is still to come in.
     *
     * @return the amount less what was booked, never below zero
     */
    public long missingCents() {
        return Math.max(0, amountCents - paidCents);
    }
}
