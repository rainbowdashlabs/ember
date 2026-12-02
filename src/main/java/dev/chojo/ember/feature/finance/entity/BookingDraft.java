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
 */
public record BookingDraft(
        @Nullable LocalDate bookedOn,
        long amountCents,
        @Nullable Integer categoryId,
        @Nullable Integer counterpartyId,
        @Nullable Integer memberId,
        @Nullable String counterpartyName,
        @Nullable String purpose) {}
