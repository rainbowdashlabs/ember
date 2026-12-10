/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * An open claim on a statement's account as the review offers it to a line.
 *
 * @param claimId     the claim
 * @param invoiceId   the invoice owning it, or null
 * @param duesEntryId the dues entry owning it, or null
 * @param direction   whether money comes in or goes out
 * @param label       what it is for: the invoice number or the plan's name
 * @param partyName   who owes or is owed
 * @param reference   its payment reference, or null
 * @param openCents   what is still owed
 * @param dueOn       the day it is due, or null
 */
public record StatementClaim(
        int claimId,
        @Nullable Integer invoiceId,
        @Nullable Integer duesEntryId,
        ClaimDirection direction,
        String label,
        String partyName,
        @Nullable String reference,
        long openCents,
        @Nullable LocalDate dueOn) {

    /**
     * The claim as the review offers it.
     *
     * @param claim the open claim
     * @param label what it is for
     * @return the offer
     */
    public static StatementClaim of(FinanceClaim claim, String label) {
        return new StatementClaim(
                claim.id(),
                claim.invoiceId(),
                claim.duesEntryId(),
                claim.direction(),
                label,
                claim.partyName(),
                claim.reference(),
                claim.openCents(),
                claim.dueOn());
    }

    /**
     * What the claim is in a statement's sign: positive for money coming in, negative for money going out.
     *
     * @return the open rest with the claim's sign
     */
    public long signedOpenCents() {
        return direction == ClaimDirection.PAYABLE ? -openCents : openCents;
    }
}
