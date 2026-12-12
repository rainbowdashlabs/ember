/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * A booking as somebody enters it.
 *
 * @param amountCents      above zero for money coming in, below zero for money going out
 * @param counterpartyId   the address book entry the money went to or came from, or null
 * @param memberId         the member it went to or came from, or null; never together with an entry
 * @param counterpartyName a name typed by hand when neither an entry nor a member is chosen
 * @param fundId           the fund of the account it goes to, or null for the account's first fund
 */
public record BookingDraft(
        @Nullable LocalDate bookedOn,
        long amountCents,
        @Nullable Integer categoryId,
        @Nullable Integer counterpartyId,
        @Nullable Integer memberId,
        @Nullable String counterpartyName,
        @Nullable String purpose,
        @Nullable Integer fundId) {

    /** A booking that names no fund, which goes to the account's first fund. */
    public BookingDraft(
            @Nullable LocalDate bookedOn,
            long amountCents,
            @Nullable Integer categoryId,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            @Nullable String counterpartyName,
            @Nullable String purpose) {
        this(bookedOn, amountCents, categoryId, counterpartyId, memberId, counterpartyName, purpose, null);
    }
}
