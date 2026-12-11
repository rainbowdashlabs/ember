/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * A claim as the lists of open items show it: who owns it, what it is for, what is owed and paid, and every booking
 * that paid on it.
 *
 * @param claimId        the claim
 * @param kind           who owns it
 * @param invoiceId      the invoice owning it, or null
 * @param duesEntryId    the dues entry owning it, or null
 * @param duesPlanId     the plan of that dues entry, or null
 * @param direction      whether money comes in or goes out
 * @param accountId      the account it is paid on
 * @param fundId         the fund of that account its payments go to
 * @param label          what it is for: the invoice number or the plan's name
 * @param partyName      who owes or is owed
 * @param memberId       the member who owes or is owed, or null; never sent to a partner station
 * @param counterpartyId the address book entry that owes or is owed, or null; never sent to a partner station
 * @param reference      its payment reference, or null
 * @param purpose        the purpose a payment carries by default
 * @param amountCents    what is owed in full
 * @param paidCents      what was paid on it
 * @param dueOn          the day it is due, or null
 * @param state          where it stands
 * @param payments       the bookings that paid on it, the earliest first, each with what the reader may do with it
 * @param actions        what the reader may do with the claim itself; only the list of open claims fills it
 */
public record ClaimView(
        int claimId,
        ClaimKind kind,
        @Nullable Integer invoiceId,
        @Nullable Integer duesEntryId,
        @Nullable Integer duesPlanId,
        ClaimDirection direction,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        String label,
        String partyName,
        @Nullable Integer memberId,
        @Nullable Integer counterpartyId,
        @Nullable String reference,
        String purpose,
        long amountCents,
        long paidCents,
        @Nullable LocalDate dueOn,
        ClaimState state,
        List<ClaimPaymentLine> payments,
        List<ClaimAction> actions) {

    /**
     * The claim as the lists show it.
     *
     * @param claim    the claim
     * @param payments the bookings that paid on it, each with what the reader may do with it
     * @param actions  what the reader may do with the claim
     * @return the view
     */
    public static ClaimView of(FinanceClaim claim, List<ClaimPaymentLine> payments, List<ClaimAction> actions) {
        ClaimKind kind = claim.invoiceId() != null
                ? ClaimKind.INVOICE
                : claim.duesEntryId() != null ? ClaimKind.DUES : ClaimKind.PARTNER;
        return new ClaimView(
                claim.id(),
                kind,
                claim.invoiceId(),
                claim.duesEntryId(),
                claim.duesPlanId(),
                claim.direction(),
                claim.accountId(),
                claim.fundId(),
                claim.label(),
                claim.partyName(),
                claim.memberId(),
                claim.counterpartyId(),
                claim.reference(),
                claim.purpose(),
                Objects.requireNonNullElse(claim.amountCents(), 0L),
                claim.paidCents(),
                claim.dueOn(),
                claim.state(),
                List.copyOf(payments),
                List.copyOf(actions));
    }

    /**
     * The claim without the member or address book entry it names, for the people of a partner station, who see the
     * party's name only.
     *
     * @return a copy without the party's ids
     */
    public ClaimView withoutPartyIds() {
        return new ClaimView(
                claimId,
                kind,
                invoiceId,
                duesEntryId,
                duesPlanId,
                direction,
                accountId,
                fundId,
                label,
                partyName,
                null,
                null,
                reference,
                purpose,
                amountCents,
                paidCents,
                dueOn,
                state,
                payments,
                actions);
    }
}
