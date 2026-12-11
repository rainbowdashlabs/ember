/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the finance panel of a member or an address book entry: the party of the path belongs to the
 * caller's station, and the caller keeps the books of an account or a fund or sorts the reimbursements. Everybody
 * else holds no finance role the panel could show anything for.
 */
@Singleton
public class FinancePartyGuards {
    private final FinanceAccessService access;
    private final FinanceAddressBookRepository book;
    private final StationMemberRepository members;

    @Inject
    public FinancePartyGuards(
            FinanceAccessService access, FinanceAddressBookRepository book, StationMemberRepository members) {
        this.access = access;
        this.book = book;
        this.members = members;
    }

    /**
     * The member of the path as a party, at the caller's station.
     *
     * @param session  the caller
     * @param memberId the member
     * @return the party
     */
    public FinanceParty requireMember(StationSession session, int memberId) {
        requireReader(session);
        members.findById(memberId)
                .filter(member -> member.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.MEMBER_NOT_HERE::raise);
        return FinanceParty.member(memberId);
    }

    /**
     * The address book entry of the path as a party, at the caller's station.
     *
     * @param session        the caller
     * @param counterpartyId the entry
     * @return the party
     */
    public FinanceParty requireCounterparty(StationSession session, int counterpartyId) {
        requireReader(session);
        book.findById(counterpartyId)
                .filter(entry -> entry.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise);
        return FinanceParty.counterparty(counterpartyId);
    }

    /** Refuses a caller who neither keeps any books nor sorts the reimbursements. */
    private void requireReader(StationSession session) {
        if (access.sortsInbox(session)) return;
        access.requirePays(session);
    }
}
