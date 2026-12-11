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
 * What one member owes under a dues plan, with what the plan sets for it.
 *
 * @param memberId     the member who owes it, null once the member is gone
 * @param memberName   the member's official name as it was when the entry was made
 * @param amountCents  what the member owes, in euro cents: the least they owe or more where they chose to pay more
 * @param minimumCents the least the member owes, which the planning counts: the plan's amount for them or what was
 *                     set by hand
 * @param reference    the reference leading the purpose of a payment, such as B7K3F9Q
 * @param paidCents    what the payments on it add up to
 * @param waiveReason  why the dues were let go, empty otherwise and for a reader who does not keep the books
 * @param unregistered whether the dues were let go because the member is no longer signed up for the appointment
 *                     the plan follows
 * @param amountSet    whether the amount was set by hand, which a change of the plan's amounts leaves alone
 * @param planName     what the plan is called
 * @param year         the year the dues are for
 * @param dueOn        the day the dues are due
 * @param accountId    the own account the dues are paid into, or null where they are collected on a partner's
 * @param fundId          the fund of the account the dues are paid into, or null where they are collected on a
 *                        partner's
 * @param sourceEventId   the appointment whose sign-ups the plan follows, or null
 * @param sourceEventDate the date of that appointment, or null
 * @param documentId   the invoice issued for the dues, null while none was
 * @param documentReference the number of that invoice as printed, null while none was issued
 * @param partnerAccountId the account of a partner station the dues are collected on, as this station knows it,
 *                         or null
 * @param leftOn       the day the member left the payers of the standing fee whose period this is, or null while
 *                     they belong to them
 * @param claimId      the claim holding what is owed and paid, which payments by claim address
 * @param actions      what the reader may do with the dues; only the lists of a plan's dues fill it, every other read
 *                     leaves it empty
 * @param requestedFrom the day from which the fee of an appointment is asked, null for asked from the start; before
 *                      it the payer sees the fee without the way to pay it
 * @param reportedPaidAt when the member reported the dues as paid, null while nothing was reported; the dues stay
 *                       open until the payment is booked
 * @param sourceGroupId  the event group whose sign-ups the plan follows, or null
 */
public record FinanceDuesEntry(
        int id,
        int planId,
        int stationId,
        @Nullable Integer memberId,
        String memberName,
        long amountCents,
        long minimumCents,
        String reference,
        long paidCents,
        DuesStatus status,
        String waiveReason,
        boolean unregistered,
        boolean amountSet,
        String planName,
        int year,
        LocalDate dueOn,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer sourceEventId,
        @Nullable LocalDate sourceEventDate,
        @Nullable Integer documentId,
        @Nullable String documentReference,
        Instant createdAt,
        Instant updatedAt,
        @Nullable Integer partnerAccountId,
        @Nullable LocalDate leftOn,
        int claimId,
        List<DuesEntryAction> actions,
        @Nullable LocalDate requestedFrom,
        @Nullable Instant reportedPaidAt,
        @Nullable Integer sourceGroupId) {

    /** Reads an entry row joined with its plan and the sum of its payments. */
    public static RowMapping<FinanceDuesEntry> map() {
        return row -> {
            long amount = row.getLong("amount_cents");
            long paid = row.getLong("paid_cents");
            return new FinanceDuesEntry(
                    row.getInt("id"),
                    row.getInt("plan_id"),
                    row.getInt("station_id"),
                    row.getObject("member_id", Integer.class),
                    row.getString("member_name"),
                    amount,
                    row.getLong("minimum_cents"),
                    row.getString("reference"),
                    paid,
                    DuesStatus.of(row.getBoolean("waived"), amount, paid),
                    row.getString("waive_reason"),
                    row.getBoolean("unregistered"),
                    row.getBoolean("amount_set"),
                    row.getString("plan_name"),
                    row.getInt("year"),
                    row.getObject("due_on", LocalDate.class),
                    row.getObject("account_id", Integer.class),
                    row.getObject("fund_id", Integer.class),
                    row.getObject("source_event_id", Integer.class),
                    row.getObject("source_event_date", LocalDate.class),
                    row.getObject("document_id", Integer.class),
                    row.getString("document_reference"),
                    row.get("created_at", INSTANT_TIMESTAMP),
                    row.get("updated_at", INSTANT_TIMESTAMP),
                    row.getObject("partner_account_id", Integer.class),
                    row.getObject("left_on", LocalDate.class),
                    row.getInt("claim_id"),
                    List.of(),
                    row.getObject("requested_from", LocalDate.class),
                    row.get("reported_paid_at", INSTANT_TIMESTAMP),
                    row.getObject("source_group_id", Integer.class));
        };
    }

    /**
     * The entry without why it was let go, for a reader who does not keep the books of its account.
     *
     * @return a copy with an empty reason
     */
    public FinanceDuesEntry withoutWaiveReason() {
        return copy("", actions);
    }

    /**
     * The entry with what its reader may do with it.
     *
     * @param allowed the actions
     * @return a copy carrying them
     */
    public FinanceDuesEntry withActions(List<DuesEntryAction> allowed) {
        return copy(waiveReason, List.copyOf(allowed));
    }

    private FinanceDuesEntry copy(String reason, List<DuesEntryAction> allowed) {
        return new FinanceDuesEntry(
                id,
                planId,
                stationId,
                memberId,
                memberName,
                amountCents,
                minimumCents,
                reference,
                paidCents,
                status,
                reason,
                unregistered,
                amountSet,
                planName,
                year,
                dueOn,
                accountId,
                fundId,
                sourceEventId,
                sourceEventDate,
                documentId,
                documentReference,
                createdAt,
                updatedAt,
                partnerAccountId,
                leftOn,
                claimId,
                allowed,
                requestedFrom,
                reportedPaidAt,
                sourceGroupId);
    }

    /**
     * What is still missing of the least the member owes, which the planning counts.
     *
     * @return the least owed less the payments, never below zero; zero for waived dues
     */
    public long missingCents() {
        return status == DuesStatus.WAIVED ? 0 : Math.max(0, minimumCents - paidCents);
    }

    /**
     * What is still owed.
     *
     * @return the amount owed less the payments, never below zero; zero for waived dues
     */
    public long leftCents() {
        if (status == DuesStatus.WAIVED) return 0;
        return Math.max(0, amountCents - paidCents);
    }
}
