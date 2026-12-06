/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * A booking as an account's list shows it.
 *
 * @param otherAccountId   for a transfer, the account on the other side; null otherwise
 * @param otherAccountName for a transfer, that account's name; null otherwise
 * @param otherFundId      for a transfer, the fund on the other side when that account is split; null otherwise
 * @param invoiceId        the invoice the booking paid, or null
 * @param confirmedBy      the number of the donation receipt that confirms the booking, or null; a confirmed
 *                         booking stays as it is
 */
public record BookingLine(
        FinanceBooking booking,
        @Nullable Integer otherAccountId,
        @Nullable String otherAccountName,
        @Nullable Integer otherFundId,
        @Nullable Integer invoiceId,
        @Nullable String confirmedBy) {}
