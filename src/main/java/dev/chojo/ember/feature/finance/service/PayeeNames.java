/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.util.Texts;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * The name a booking or an invoice keeps of whoever the money goes to or comes from: an address book entry, a
 * member, or a name typed by hand. The name is written down when entered, so the record stays readable when
 * the entry or the member is gone.
 */
@Singleton
public class PayeeNames {
    private static final int NAME_LIMIT = 200;

    private final FinanceAddressBookRepository book;
    private final StationMemberRepository members;
    private final MemberNameResolver names;

    @Inject
    public PayeeNames(FinanceAddressBookRepository book, StationMemberRepository members, MemberNameResolver names) {
        this.book = book;
        this.members = members;
        this.names = names;
    }

    /**
     * The official names of members of a station, read at once, as a list of dues names them.
     *
     * @param memberIds the members, already known to belong to the station
     * @return each member's official name, by member
     */
    public Map<Integer, String> officialNames(Collection<Integer> memberIds) {
        names.identified(memberIds);
        var official = new HashMap<Integer, String>();
        memberIds.forEach(id -> official.put(id, names.official(id)));
        return official;
    }

    /**
     * The names members of a station go by on its own screens, read at once, as a list of invoices names who uploaded
     * them.
     *
     * @param memberIds the members, already known to belong to the station
     * @return each member's name, by member, without the members no longer known
     */
    public Map<Integer, String> calledNames(Collection<Integer> memberIds) {
        names.identified(memberIds);
        var called = new HashMap<Integer, String>();
        memberIds.forEach(id -> {
            String name = names.called(id);
            if (name != null) called.put(id, name);
        });
        return called;
    }

    /**
     * The name to keep, after checking that the entry or member belongs to the station.
     *
     * @param stationId      the station
     * @param counterpartyId the address book entry, or null
     * @param memberId       the member, or null; never together with an entry
     * @param typed          the name typed by hand, used when neither is chosen
     * @return the name, empty when nobody is named
     */
    public String nameOf(
            int stationId, @Nullable Integer counterpartyId, @Nullable Integer memberId, @Nullable String typed) {
        if (counterpartyId != null && memberId != null) throw FinanceRefusal.BOOKING_TWO_PAYEES.raise();
        if (counterpartyId != null) {
            return book.findById(counterpartyId)
                    .filter(found -> found.stationId() == stationId)
                    .orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise)
                    .name();
        }
        if (memberId != null) {
            members.findById(memberId)
                    .filter(found -> found.stationId() == stationId)
                    .orElseThrow(FinanceRefusal.MEMBER_NOT_HERE::raise);
            return names.official(memberId);
        }
        String name = Texts.strip(typed);
        if (name.length() > NAME_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        return name;
    }
}
