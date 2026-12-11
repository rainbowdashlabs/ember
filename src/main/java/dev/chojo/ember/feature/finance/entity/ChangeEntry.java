/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * One change about to be recorded in a station's finance log: where it happened, on what, what was done, and the
 * changed fields before and after as readable values.
 *
 * @param stationId       the station whose finances changed
 * @param accountId       the account it happened on, or null for one that concerns no account
 * @param fundId          the fund it happened on, or null
 * @param budgetId        the budget it happened on, or null
 * @param subject         the kind of thing changed
 * @param subjectId       the id of the thing changed, or null
 * @param subjectMemberId the member the entry is about, or null
 * @param bookingYear     the financial year of the booking concerned, or null
 * @param bookingNumber   the number of that booking, or null
 * @param action          what was done
 * @param label           the thing as it reads, for the history list
 * @param before          the changed fields before, or null for a creation
 * @param after           the changed fields after, or null for a deletion
 */
public record ChangeEntry(
        int stationId,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer budgetId,
        ChangeSubject subject,
        @Nullable Integer subjectId,
        @Nullable Integer subjectMemberId,
        @Nullable Integer bookingYear,
        @Nullable Integer bookingNumber,
        ChangeAction action,
        String label,
        @Nullable Map<String, Object> before,
        @Nullable Map<String, Object> after) {

    /**
     * A change on a thing, with no account, fund, budget, member or booking named yet.
     *
     * @param stationId the station
     * @param subject   the kind of thing
     * @param subjectId the thing, or null
     * @param action    what was done
     * @param label     the thing as it reads
     * @return the entry
     */
    public static ChangeEntry of(
            int stationId, ChangeSubject subject, @Nullable Integer subjectId, ChangeAction action, String label) {
        return new ChangeEntry(
                stationId, null, null, null, subject, subjectId, null, null, null, action, label, null, null);
    }

    /**
     * The entry placed on an account and one of its funds.
     *
     * @param account the account, or null
     * @param fund    the fund, or null
     * @return the entry
     */
    public ChangeEntry on(@Nullable Integer account, @Nullable Integer fund) {
        return new ChangeEntry(
                stationId,
                account,
                fund,
                budgetId,
                subject,
                subjectId,
                subjectMemberId,
                bookingYear,
                bookingNumber,
                action,
                label,
                before,
                after);
    }

    /**
     * The entry placed on a budget.
     *
     * @param budget the budget
     * @return the entry
     */
    public ChangeEntry onBudget(@Nullable Integer budget) {
        return new ChangeEntry(
                stationId,
                accountId,
                fundId,
                budget,
                subject,
                subjectId,
                subjectMemberId,
                bookingYear,
                bookingNumber,
                action,
                label,
                before,
                after);
    }

    /**
     * The entry about a member.
     *
     * @param member the member, or null
     * @return the entry
     */
    public ChangeEntry about(@Nullable Integer member) {
        return new ChangeEntry(
                stationId,
                accountId,
                fundId,
                budgetId,
                subject,
                subjectId,
                member,
                bookingYear,
                bookingNumber,
                action,
                label,
                before,
                after);
    }

    /**
     * The entry naming the booking it concerns by its year and number.
     *
     * @param year   the financial year
     * @param number the booking's number
     * @return the entry
     */
    public ChangeEntry booking(int year, int number) {
        return new ChangeEntry(
                stationId,
                accountId,
                fundId,
                budgetId,
                subject,
                subjectId,
                subjectMemberId,
                year,
                number,
                action,
                label,
                before,
                after);
    }

    /**
     * The entry with the changed fields.
     *
     * @param fieldsBefore the fields before, or null
     * @param fieldsAfter  the fields after, or null
     * @return the entry
     */
    public ChangeEntry fields(@Nullable Map<String, Object> fieldsBefore, @Nullable Map<String, Object> fieldsAfter) {
        return new ChangeEntry(
                stationId,
                accountId,
                fundId,
                budgetId,
                subject,
                subjectId,
                subjectMemberId,
                bookingYear,
                bookingNumber,
                action,
                label,
                fieldsBefore,
                fieldsAfter);
    }
}
