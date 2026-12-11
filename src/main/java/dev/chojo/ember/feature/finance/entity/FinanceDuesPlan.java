/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * What the members owe as dues for one year, with how far the entries under it are paid.
 *
 * @param accountId    the own account the dues are paid into, or null where they are collected on a partner's
 * @param fundId       the fund of the account the dues are paid into, or null where they are collected on a partner's
 * @param categoryId   the category of income the payments are booked on, or null where they are collected on a
 *                     partner's account
 * @param amountCents  what a member owes where none of the rates matches them
 * @param membersRaise whether a member may set their own open dues higher than the plan asks of them
 * @param sourceEventId   the appointment whose accepted sign-ups the plan follows as a payment request, or null
 * @param sourceEventDate the date of that appointment, or null
 * @param rates        other amounts for the members of some groups or the carriers of some tags
 * @param entryCount   how many members owe dues under the plan
 * @param openCount    how many of them have not paid in full and were not let go
 * @param paidCount    how many of them paid in full and were not let go
 * @param missingCents the least the members still owe together, counting only what each must pay at minimum
 * @param paidCents    what was paid under the plan so far
 * @param partnerAccountId  the account or fund of a partner station the dues are collected on, as this station
 *                          knows it, or null
 * @param partnerCategoryId the category at the partner station the payments are booked on, or null
 * @param feeId        the standing fee the plan is the period of, for its year, or null for a plan of its own
 * @param overdueSentAt when the members still owing under a period were reminded after its due date, or null
 * @param requestedFrom the day from which a fee for an appointment is asked of its payers, or null for asked from
 *                      the start
 * @param requestedSentAt when the payers were notified that the fee is asked now, or null while they were not
 * @param sourceGroupId the event group whose accepted sign-ups the plan follows as a payment request, or null
 */
public record FinanceDuesPlan(
        int id,
        int stationId,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer categoryId,
        String name,
        int year,
        long amountCents,
        LocalDate dueOn,
        boolean membersRaise,
        @Nullable Integer sourceEventId,
        @Nullable LocalDate sourceEventDate,
        List<FinanceDuesRate> rates,
        int entryCount,
        int openCount,
        int paidCount,
        long missingCents,
        long paidCents,
        Instant createdAt,
        Instant updatedAt,
        @Nullable Integer partnerAccountId,
        @Nullable Integer partnerCategoryId,
        @Nullable Integer feeId,
        @Nullable Instant overdueSentAt,
        @Nullable LocalDate requestedFrom,
        @Nullable Instant requestedSentAt,
        @Nullable Integer sourceGroupId) {

    /** Reads a plan row with its totals; the rates are added with {@link #withRates}. */
    public static RowMapping<FinanceDuesPlan> map() {
        return row -> new FinanceDuesPlan(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getObject("account_id", Integer.class),
                row.getObject("fund_id", Integer.class),
                row.getObject("category_id", Integer.class),
                row.getString("name"),
                row.getInt("year"),
                row.getLong("amount_cents"),
                row.getObject("due_on", LocalDate.class),
                row.getBoolean("members_raise"),
                row.getObject("source_event_id", Integer.class),
                row.getObject("source_event_date", LocalDate.class),
                List.of(),
                row.getInt("entry_count"),
                row.getInt("open_count"),
                row.getInt("paid_count"),
                row.getLong("missing_cents"),
                row.getLong("paid_cents"),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("updated_at", INSTANT_TIMESTAMP),
                row.getObject("partner_account_id", Integer.class),
                row.getObject("partner_category_id", Integer.class),
                row.getObject("fee_id", Integer.class),
                row.get("overdue_sent_at", INSTANT_TIMESTAMP),
                row.getObject("requested_from", LocalDate.class),
                row.get("requested_sent_at", INSTANT_TIMESTAMP),
                row.getObject("source_group_id", Integer.class));
    }

    /**
     * The plan with its rates.
     *
     * @param rates the rates
     * @return a copy carrying them
     */
    public FinanceDuesPlan withRates(List<FinanceDuesRate> rates) {
        return new FinanceDuesPlan(
                id,
                stationId,
                accountId,
                fundId,
                categoryId,
                name,
                year,
                amountCents,
                dueOn,
                membersRaise,
                sourceEventId,
                sourceEventDate,
                List.copyOf(rates),
                entryCount,
                openCount,
                paidCount,
                missingCents,
                paidCents,
                createdAt,
                updatedAt,
                partnerAccountId,
                partnerCategoryId,
                feeId,
                overdueSentAt,
                requestedFrom,
                requestedSentAt,
                sourceGroupId);
    }

    /**
     * Whether the plan is a participation fee, following the sign-ups of an appointment date or of an event group.
     *
     * @return true for a fee that follows sign-ups
     */
    public boolean followsSignUps() {
        return sourceEventId != null || sourceGroupId != null;
    }

    /**
     * Whether the dues are collected on an account of a partner station rather than an own account.
     *
     * @return true for a plan without an own account
     */
    public boolean collectedByPartner() {
        return accountId == null;
    }

    /**
     * What a member owes under the plan: the lowest rate matching their groups and tags, else the plan's amount.
     *
     * @param groupIds the member's groups
     * @param tagIds   the member's tags
     * @return the amount in euro cents
     */
    public long amountFor(List<Integer> groupIds, List<Integer> tagIds) {
        return FinanceDuesRate.lowestFor(amountCents, rates, groupIds, tagIds);
    }
}
