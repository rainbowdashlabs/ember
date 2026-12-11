/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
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

/**
 * Who sorts and who handles a reimbursement.
 *
 * <p>A reimbursement is filed with the station and waits to be sorted: the holders of the finance manager permission
 * and the bookkeepers of any whole account assign it to an account and fund. From then on it lands with the
 * bookkeepers of that fund, or, where nobody but the member who filed it keeps the fund's own books, with the
 * bookkeepers of the whole account, and where nobody but that member keeps those either, with the sorters again.
 * Whoever keeps the books of the fund, on its own or as part of the whole account, handles it; the sorters handle it
 * only while nobody else keeps those books. The member who filed it reads it, but never acts on it.
 */
@Singleton
public class ReimbursementHandlers {
    private final FinanceAccountRepository accounts;
    private final FinanceFundRepository funds;
    private final RestrictionService restrictions;

    @Inject
    public ReimbursementHandlers(
            FinanceAccountRepository accounts, FinanceFundRepository funds, RestrictionService restrictions) {
        this.accounts = accounts;
        this.funds = funds;
        this.restrictions = restrictions;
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
     * The current members keeping the books of each account of a station as a whole and of each fund on its own.
     *
     * @param stationId the station
     * @return the bookkeepers
     */
    public Keepers keepers(int stationId) {
        var named = new HashMap<Integer, RestrictionAudience>();
        var byFund = new HashMap<Integer, List<Integer>>();
        for (FinanceFund fund : funds.findByStation(stationId)) {
            var audience = restrictions.audienceOf(RestrictionType.FINANCE_FUND_BOOKKEEPERS, fund.id());
            if (audience.namesNobody()) {
                byFund.put(fund.id(), List.of());
            } else {
                named.put(fund.id(), audience);
            }
        }
        byFund.putAll(restrictions.membersIn(stationId, named));
        return new Keepers(bookkeepers(stationId), Map.copyOf(byFund));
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
     * The bookkeepers of one place other than a member.
     *
     * @param bookkeepers the bookkeepers by account or by fund
     * @param id          the account or fund
     * @param memberId    the member left out, or null
     * @return the bookkeepers of the place other than the member
     */
    public static List<Integer> keepersFor(
            Map<Integer, List<Integer>> bookkeepers, int id, @Nullable Integer memberId) {
        return bookkeepers.getOrDefault(id, List.of()).stream()
                .filter(keeper -> !keeper.equals(memberId))
                .toList();
    }

    /**
     * Whoever sorts the reimbursements and the invoice inbox of a station: the holders of the finance manager
     * permission and the bookkeepers of any whole account.
     *
     * @param stationId the station
     * @return the audience
     */
    public StationAudience sorters(int stationId) {
        return StationAudience.holders(stationId, StationPermission.FINANCE_MANAGER)
                .and(StationAudience.members(anyBookkeeper(bookkeepers(stationId))));
    }

    /**
     * The bookkeepers of a station's accounts and funds.
     *
     * @param byAccount the members keeping the books of each account as a whole
     * @param byFund    the members keeping the books of each fund on its own
     */
    public record Keepers(Map<Integer, List<Integer>> byAccount, Map<Integer, List<Integer>> byFund) {
        /**
         * Who an assigned reimbursement lands with: the fund's own bookkeepers, or else the bookkeepers of the whole
         * account, each without the member who filed it. Empty where nobody else keeps either, so it lands with the
         * sorters.
         *
         * @param accountId the account it is assigned to
         * @param fundId    the fund it is assigned to, or null
         * @param memberId  the member who filed it, or null once they are gone
         * @return the members it lands with
         */
        public List<Integer> landsWith(int accountId, @Nullable Integer fundId, @Nullable Integer memberId) {
            var ofFund = fundId == null ? List.<Integer>of() : keepersFor(byFund, fundId, memberId);
            return ofFund.isEmpty() ? keepersFor(byAccount, accountId, memberId) : ofFund;
        }

        /**
         * The members keeping the books of any whole account, who sort reimbursements along with the finance
         * managers.
         *
         * @return the members
         */
        public Set<Integer> anyAccountKeeper() {
            return anyBookkeeper(byAccount);
        }

        /**
         * Whether somebody handles a reimbursement on its account and fund, leaving aside whether it is their own.
         *
         * @param actor     who acts
         * @param accountId the account it is assigned to, or null while it waits to be sorted
         * @param fundId    the fund it is assigned to, or null
         * @param memberId  the member who filed it, or null once they are gone
         * @return true for a keeper of the fund or of the whole account, or for a sorter while nobody but the member
         *     keeps either; false while it is not assigned
         */
        public boolean handles(
                FinanceActor actor, @Nullable Integer accountId, @Nullable Integer fundId, @Nullable Integer memberId) {
            if (accountId == null) return false;
            if (actor.reach().books(accountId, fundId)) return true;
            return landsWith(accountId, fundId, memberId).isEmpty() && actor.sortsInbox();
        }
    }
}
