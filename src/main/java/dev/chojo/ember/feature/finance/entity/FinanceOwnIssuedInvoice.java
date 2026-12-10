/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * An invoice the organisation issued to a member or to somebody in their care, as the member reads it under their own
 * finances: what it asks for, what is still open and whether a payment code is offered.
 *
 * @param documentId  the issued document, whose PDF the member downloads
 * @param reference   its number as printed, such as {@code RE-2026-0012}
 * @param issuedOn    the day it was issued
 * @param dueOn       the day it is due, or null where it names none
 * @param purpose     what it is for
 * @param recipient   the name it is addressed to
 * @param ward        whether it is addressed to somebody in the member's care rather than the member
 * @param amountCents what it asks for, in euro cents
 * @param openCents   what is still open of it, in euro cents
 * @param state       where it stands in the finances
 * @param payable     whether something is open to pay, so a payment code is offered
 */
public record FinanceOwnIssuedInvoice(
        int documentId,
        String reference,
        LocalDate issuedOn,
        @Nullable LocalDate dueOn,
        String purpose,
        String recipient,
        boolean ward,
        long amountCents,
        long openCents,
        ClaimState state,
        boolean payable) {}
