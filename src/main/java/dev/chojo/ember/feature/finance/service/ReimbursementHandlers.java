/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Who handles a reimbursement: the bookkeepers of the account its receipt is on. While the receipt is on no account,
 * or on one nobody but the member who asked for it keeps the books of, whoever sorts the inbox handles it instead: the
 * holders of the finance manager permission and the bookkeepers of any account. The member who asked for it reads it,
 * but never acts on it.
 */
@Singleton
public class ReimbursementHandlers {
    private final FinanceAccessService access;
    private final FinanceAccountRepository accounts;
    private final RestrictionService restrictions;

    @Inject
    public ReimbursementHandlers(
            FinanceAccessService access, FinanceAccountRepository accounts, RestrictionService restrictions) {
        this.access = access;
        this.accounts = accounts;
        this.restrictions = restrictions;
    }

    /**
     * What the caller handles.
     *
     * @param session the caller
     * @return the caller's handling
     */
    public Handling of(StationSession session) {
        var readable = access.readable(session);
        var booked = readable.stream()
                .filter(each -> each.access().books())
                .map(each -> each.account().id())
                .collect(Collectors.toSet());
        return new Handling(
                booked, FinanceAccessService.sortsInbox(session, readable), bookkeepers(session.stationId()));
    }

    /**
     * The current members keeping the books of each account of a station, reading the station's members once.
     *
     * @param stationId the station
     * @return the bookkeepers by account; an account naming nobody is kept by nobody
     */
    public Map<Integer, List<Integer>> bookkeepers(int stationId) {
        var named = new HashMap<Integer, RestrictionAudience>();
        var result = new HashMap<Integer, List<Integer>>();
        for (FinanceAccount account : accounts.findByStation(stationId)) {
            var audience = restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, account.id());
            if (audience.namesNobody()) {
                result.put(account.id(), List.of());
            } else {
                named.put(account.id(), audience);
            }
        }
        result.putAll(restrictions.membersIn(stationId, named));
        return result;
    }

    /**
     * The members keeping the books of any account of a station.
     *
     * @param bookkeepers the bookkeepers by account, as {@link #bookkeepers(int)} reads them
     * @return the members
     */
    public static Set<Integer> anyBookkeeper(Map<Integer, List<Integer>> bookkeepers) {
        var members = new HashSet<Integer>();
        bookkeepers.values().forEach(members::addAll);
        return members;
    }

    /**
     * Whether an account has a bookkeeper who can act on a member's reimbursement, which is anybody but that member.
     *
     * @param bookkeepers the bookkeepers by account, as {@link #bookkeepers(int)} reads them
     * @param accountId   the account
     * @param memberId    the member who asked for the reimbursement, or null once they are gone
     * @return the bookkeepers of the account other than the member
     */
    public static List<Integer> keepersFor(
            Map<Integer, List<Integer>> bookkeepers, int accountId, @Nullable Integer memberId) {
        return bookkeepers.getOrDefault(accountId, List.of()).stream()
                .filter(keeper -> !keeper.equals(memberId))
                .toList();
    }

    /**
     * What a caller handles.
     *
     * @param booked      the accounts the caller keeps the books of
     * @param sorts       whether the caller sorts the inbox
     * @param bookkeepers the bookkeepers of every account of the station
     */
    public record Handling(Set<Integer> booked, boolean sorts, Map<Integer, List<Integer>> bookkeepers) {
        /**
         * Whether the caller handles a member's receipt on an account.
         *
         * @param accountId the account the receipt is on, or null while it is on none
         * @param memberId  the member who asked for the reimbursement, or null once they are gone
         * @return true for a bookkeeper of the account, or for one who sorts the inbox while nobody but the member
         *     keeps its books
         */
        public boolean handles(@Nullable Integer accountId, @Nullable Integer memberId) {
            if (accountId == null
                    || keepersFor(bookkeepers, accountId, memberId).isEmpty()) return sorts;
            return booked.contains(accountId);
        }
    }
}
