/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A fee the members owe every year, such as the membership fee, with the periods it opened. Each period is a dues
 * plan of its own, which takes the fee's amount, rates and due date as they were when it opened.
 *
 * @param accountId         the own account the fee is paid into, or null where it is collected on a partner's
 * @param fundId            the fund of that account, or null where it is collected on a partner's
 * @param categoryId        the category of income the payments are booked on, or null where it is collected on a
 *                          partner's account
 * @param partnerAccountId  the account of a partner station the fee is collected on, as this station knows it, or
 *                          null
 * @param partnerCategoryId the category at the partner station the payments are booked on, or null
 * @param name              what the fee is called
 * @param amountCents       the full amount a member owes where no rate matches them
 * @param requestMonth      the month of the day each year the period opens
 * @param requestDay        that day of the month
 * @param dueMonth          the month of the day each year the fee is due
 * @param dueDay            that day of the month
 * @param firstYear         the first year the fee opens a period for
 * @param joinRule          whether a member joining after the due date pays in the year of joining
 * @param membersRaise      whether a member may set their own open dues higher
 * @param active            whether the fee still opens periods
 * @param reactivatedOn     the day at the station the fee was last taken back into use, or null where it never was
 * @param rates             other amounts for the members of some groups or the carriers of some tags
 * @param payers            who pays the fee; naming nobody means every member
 * @param periods           the periods it opened, the latest year first
 */
public record FinanceDuesFee(
        int id,
        int stationId,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer categoryId,
        @Nullable Integer partnerAccountId,
        @Nullable Integer partnerCategoryId,
        String name,
        long amountCents,
        int requestMonth,
        int requestDay,
        int dueMonth,
        int dueDay,
        int firstYear,
        DuesJoinRule joinRule,
        boolean membersRaise,
        boolean active,
        @Nullable LocalDate reactivatedOn,
        List<FinanceDuesRate> rates,
        RestrictionAudience payers,
        List<FinanceDuesPeriod> periods,
        Instant createdAt,
        Instant updatedAt) {

    /** Reads a fee row; rates, payers and periods are added with {@link #with}. */
    public static RowMapping<FinanceDuesFee> map() {
        return row -> new FinanceDuesFee(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getObject("account_id", Integer.class),
                row.getObject("fund_id", Integer.class),
                row.getObject("category_id", Integer.class),
                row.getObject("partner_account_id", Integer.class),
                row.getObject("partner_category_id", Integer.class),
                row.getString("name"),
                row.getLong("amount_cents"),
                row.getInt("request_month"),
                row.getInt("request_day"),
                row.getInt("due_month"),
                row.getInt("due_day"),
                row.getInt("first_year"),
                row.getEnum("join_rule", DuesJoinRule.class),
                row.getBoolean("members_raise"),
                row.getBoolean("active"),
                row.getObject("reactivated_on", LocalDate.class),
                List.of(),
                RestrictionAudience.empty(),
                List.of(),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("updated_at", INSTANT_TIMESTAMP));
    }

    /**
     * The fee with its rates, payers and periods.
     *
     * @param rates   the rates
     * @param payers  who pays it
     * @param periods the periods it opened
     * @return a copy carrying them
     */
    public FinanceDuesFee with(
            List<FinanceDuesRate> rates, RestrictionAudience payers, List<FinanceDuesPeriod> periods) {
        return new FinanceDuesFee(
                id,
                stationId,
                accountId,
                fundId,
                categoryId,
                partnerAccountId,
                partnerCategoryId,
                name,
                amountCents,
                requestMonth,
                requestDay,
                dueMonth,
                dueDay,
                firstYear,
                joinRule,
                membersRaise,
                active,
                reactivatedOn,
                List.copyOf(rates),
                payers,
                List.copyOf(periods),
                createdAt,
                updatedAt);
    }

    /**
     * Whether the fee is collected on an account of a partner station rather than an own account.
     *
     * @return true for a fee without an own account
     */
    public boolean collectedByPartner() {
        return accountId == null;
    }

    /**
     * What a member owes under the fee: the lowest rate matching their groups and tags, else the full amount.
     *
     * @param groupIds the member's groups
     * @param tagIds   the member's tags
     * @return the amount in euro cents
     */
    public long amountFor(List<Integer> groupIds, List<Integer> tagIds) {
        return FinanceDuesRate.lowestFor(amountCents, rates, groupIds, tagIds);
    }
}
