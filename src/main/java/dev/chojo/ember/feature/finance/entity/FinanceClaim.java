/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * What somebody owes the station or the station owes somebody, with what was paid on it so far. Whether it is open
 * or settled is read off its payments, never stored.
 *
 * @param id               the claim
 * @param stationId        the station that holds it
 * @param duesEntryId      the dues entry that owns it, or null
 * @param invoiceId        the invoice that owns it, or null
 * @param direction        whether money comes in or goes out
 * @param accountId        the account it is paid on, or null for a draft or a partner's account
 * @param fundId           the fund of that account its payments are booked on, or null
 * @param categoryId       the category its payments are booked on, or null
 * @param partnerAccountId the partner's account it is paid on, or null
 * @param amountCents      what is owed in full, null only while a draft
 * @param memberId         the member who owes or is owed, or null
 * @param counterpartyId   the address book entry that owes or is owed, or null
 * @param partyName        the name of whoever owes or is owed, as it was when the claim was made
 * @param label            what it is for, as lists show it
 * @param reference        the payment reference, or null
 * @param purpose          the purpose a payment carries by default
 * @param dueOn            the day it is due, or null
 * @param releaseKind      why it was let go, or null while it is owed
 * @param releaseNote      the reason shown, empty when none
 * @param paidCents        what its payments come to
 * @param state            where it stands
 * @param originPartnerId  the partner station whose dues the claim copies, or null
 * @param originRef        the dues entry at that partner station the copy stands for, or null
 * @param duesPlanId       the plan of the dues entry owning the claim, or null
 */
public record FinanceClaim(
        int id,
        int stationId,
        @Nullable Integer duesEntryId,
        @Nullable Integer invoiceId,
        ClaimDirection direction,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer categoryId,
        @Nullable Integer partnerAccountId,
        @Nullable Long amountCents,
        @Nullable Integer memberId,
        @Nullable Integer counterpartyId,
        String partyName,
        String label,
        @Nullable String reference,
        String purpose,
        @Nullable LocalDate dueOn,
        @Nullable ClaimReleaseKind releaseKind,
        String releaseNote,
        long paidCents,
        ClaimState state,
        @Nullable Integer originPartnerId,
        @Nullable Integer originRef,
        @Nullable Integer duesPlanId) {

    /**
     * What is still owed, never below zero.
     *
     * @return the open rest in cents
     */
    public long openCents() {
        long amount = amountCents == null ? 0 : amountCents;
        return Math.max(0, amount - paidCents);
    }

    private static @Nullable ClaimReleaseKind releaseKindOf(@Nullable String kind) {
        return kind == null ? null : ClaimReleaseKind.valueOf(kind);
    }

    /** Reads a claim row with its paid sum and state. */
    public static RowMapping<FinanceClaim> map() {
        return row -> new FinanceClaim(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getObject("dues_entry_id", Integer.class),
                row.getObject("invoice_id", Integer.class),
                row.getEnum("direction", ClaimDirection.class),
                row.getObject("account_id", Integer.class),
                row.getObject("fund_id", Integer.class),
                row.getObject("category_id", Integer.class),
                row.getObject("partner_account_id", Integer.class),
                row.getObject("amount_cents", Long.class),
                row.getObject("member_id", Integer.class),
                row.getObject("counterparty_id", Integer.class),
                row.getString("party_name"),
                row.getString("label"),
                row.getString("reference"),
                row.getString("purpose"),
                row.getObject("due_on", LocalDate.class),
                releaseKindOf(row.getString("release_kind")),
                row.getString("release_note"),
                row.getLong("paid_cents"),
                row.getEnum("state", ClaimState.class),
                row.getObject("origin_partner_id", Integer.class),
                row.getObject("origin_ref", Integer.class),
                row.getObject("dues_plan_id", Integer.class));
    }
}
