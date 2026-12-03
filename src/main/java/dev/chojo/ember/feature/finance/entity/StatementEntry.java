/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * One line of a statement file as it was read, before it is stored.
 *
 * @param bookedOn          the day the bank booked the money
 * @param amountCents       above zero for money coming in, below zero for money going out, never zero
 * @param purpose           the purpose text, empty when there is none
 * @param counterpartyName  who paid or was paid, empty when not listed
 * @param counterpartyIban  their IBAN in its electronic form, or null when not listed
 * @param bankReference     the reference the bank or the payer gave the line, empty when there is none
 */
public record StatementEntry(
        LocalDate bookedOn,
        long amountCents,
        String purpose,
        String counterpartyName,
        @Nullable String counterpartyIban,
        String bankReference) {}
