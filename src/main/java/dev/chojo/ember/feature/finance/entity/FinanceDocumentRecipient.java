/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * Whom an outgoing finance document is addressed to: a member, an address book entry, or a name typed by hand.
 * The address and the e-mail address fill in what the member or the entry lacks, and replace what they have.
 *
 * @param memberId       the member, or null
 * @param counterpartyId the address book entry, or null; never together with a member
 * @param name           the name typed by hand where neither is chosen
 * @param address        the postal address to print, or null to take the entry's
 * @param email          where it is mailed, or null to take the member's or the entry's
 */
public record FinanceDocumentRecipient(
        @Nullable Integer memberId,
        @Nullable Integer counterpartyId,
        @Nullable String name,
        @Nullable String address,
        @Nullable String email) {}
