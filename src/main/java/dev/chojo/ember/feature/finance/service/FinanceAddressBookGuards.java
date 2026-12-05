/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the address book routes: an entry or a member given in the path belongs to the
 * caller's station, and the caller keeps the books of an account there. Anything else answers as not being
 * there, so an id of another station reveals nothing.
 */
@Singleton
public class FinanceAddressBookGuards {
    private final FinanceAddressBookService book;

    @Inject
    public FinanceAddressBookGuards(FinanceAddressBookService book) {
        this.book = book;
    }

    /**
     * The address book entry of the path, at the caller's station.
     *
     * @param session        the caller
     * @param counterpartyId the entry
     * @return the entry
     */
    public Counterparty requireCounterparty(StationSession session, int counterpartyId) {
        return book.requireCounterparty(session, counterpartyId);
    }

    /**
     * The member of the path, at the caller's station.
     *
     * @param session  the caller
     * @param memberId the member
     * @return the member's id
     */
    public int requireMember(StationSession session, int memberId) {
        return book.requireMemberHere(session, memberId);
    }
}
