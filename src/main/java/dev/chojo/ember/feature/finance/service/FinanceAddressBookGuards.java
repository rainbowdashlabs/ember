/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the address book routes: an entry or a member given in the path belongs to the
 * caller's station, and the caller pays for an account or a fund there. Anything else answers as not being
 * there, so an id of another station reveals nothing.
 */
@Singleton
public class FinanceAddressBookGuards {
    private final FinanceAccessService access;
    private final FinanceAddressBookRepository book;
    private final StationMemberRepository members;

    @Inject
    public FinanceAddressBookGuards(
            FinanceAccessService access, FinanceAddressBookRepository book, StationMemberRepository members) {
        this.access = access;
        this.book = book;
        this.members = members;
    }

    /**
     * The address book entry of the path, at the caller's station, for somebody who pays there.
     *
     * @param session        the caller
     * @param counterpartyId the entry
     * @return the entry
     */
    public Counterparty requireCounterparty(StationSession session, int counterpartyId) {
        access.requirePays(session);
        return book.findById(counterpartyId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise);
    }

    /**
     * The address book entry of the path, at the caller's station, for somebody who keeps the books of a whole account
     * there, which changing the address book takes.
     *
     * @param session        the caller
     * @param counterpartyId the entry
     * @return the entry
     */
    public Counterparty requireCounterpartyToChange(StationSession session, int counterpartyId) {
        access.requireKeepsBooks(session);
        return requireCounterparty(session, counterpartyId);
    }

    /**
     * The member of the path, at the caller's station, for somebody who keeps the books of a whole account there,
     * which changing a member's bank details takes.
     *
     * @param session  the caller
     * @param memberId the member
     * @return the member's id
     */
    public int requireMemberToChange(StationSession session, int memberId) {
        access.requireKeepsBooks(session);
        return requireMember(session, memberId);
    }

    /**
     * The member of the path, at the caller's station, for somebody who pays there.
     *
     * @param session  the caller
     * @param memberId the member
     * @return the member's id
     */
    public int requireMember(StationSession session, int memberId) {
        access.requirePays(session);
        return members.findById(memberId)
                .filter(member -> member.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.MEMBER_NOT_HERE::raise)
                .id();
    }
}
