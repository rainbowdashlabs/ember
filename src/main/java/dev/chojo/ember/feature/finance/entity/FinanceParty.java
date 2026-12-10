/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * Whoever money is owed to or by, or paid to or by: a member of the station or an entry of its address book, exactly
 * one of them.
 *
 * @param memberId       the member, or null for an address book entry
 * @param counterpartyId the address book entry, or null for a member
 */
public record FinanceParty(
        @Nullable Integer memberId, @Nullable Integer counterpartyId) {

    /**
     * A member as the party.
     *
     * @param memberId the member
     * @return the party
     */
    public static FinanceParty member(int memberId) {
        return new FinanceParty(memberId, null);
    }

    /**
     * An address book entry as the party.
     *
     * @param counterpartyId the entry
     * @return the party
     */
    public static FinanceParty counterparty(int counterpartyId) {
        return new FinanceParty(null, counterpartyId);
    }
}
