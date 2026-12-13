/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.ReadableFund;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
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
 * Who may read and book on which finance account.
 *
 * <p>An account is read by the people named among its bookkeepers or its viewers, or by every member when it
 * is open to members, and booked on by its bookkeepers. Nobody gets through for holding a permission: an account
 * naming nobody is closed to everybody, the people who set up the station's finances included, until they name
 * themselves. An account another station keeps, or one the reader may not read, is answered as not being there.
 */
@Singleton
public class FinanceAccessService {
    private final FinanceAccountRepository accounts;
    private final FinanceFundRepository funds;
    private final RestrictionService restrictions;
    private final FinanceBudgetRepository budgets;

    @Inject
    public FinanceAccessService(
            FinanceAccountRepository accounts,
            FinanceFundRepository funds,
            RestrictionService restrictions,
            FinanceBudgetRepository budgets) {
        this.accounts = accounts;
        this.funds = funds;
        this.restrictions = restrictions;
        this.budgets = budgets;
    }

    /**
     * Who a member acts as on the station's finances: the accounts and funds they reach, the budgets they own, and
     * what holding the finance permissions adds.
     *
     * @param session the member
     * @return the actor
     */
    public FinanceActor actorOf(StationSession session) {
        var readable = readable(session);
        return new FinanceActor(
                session.stationId(),
                session.member().id(),
                session.hasPermission(StationPermission.FINANCE_MANAGER),
                readable,
                readableFunds(session, readable),
                budgets.ownedBy(session.stationId(), session.member().id()),
                sortsInbox(session, readable),
                session.hasPermission(StationPermission.FINANCE_BUDGET_READ),
                ChangeActor.of(session));
    }

    /**
     * What a member may do with one fund: what they may do with the whole account, or else what the fund's own
     * people grant them.
     *
     * @param account  the account
     * @param fund     a fund of it
     * @param memberId the member
     * @return the access, {@link AccountAccess#NONE} when neither grants any
     */
    public AccountAccess fundAccessOf(FinanceAccount account, FinanceFund fund, int memberId) {
        var whole = accessOf(account, memberId);
        if (whole.books()) return whole;
        if (restrictions.restrictedTo(RestrictionType.FINANCE_FUND_BOOKKEEPERS, fund.id(), memberId)) {
            return AccountAccess.BOOKKEEPER;
        }
        if (whole.reads() || restrictions.restrictedTo(RestrictionType.FINANCE_FUND_VIEWERS, fund.id(), memberId)) {
            return AccountAccess.VIEWER;
        }
        return AccountAccess.NONE;
    }

    /**
     * The funds a member reads or keeps the books of without reading the whole account they are part of.
     *
     * @param session the member
     * @return the funds, with their accounts
     */
    public List<ReadableFund> readableFunds(StationSession session) {
        return readableFunds(session, readable(session));
    }

    /**
     * The funds a member reads or keeps the books of beyond the whole accounts already known to be theirs.
     *
     * @param session  the member
     * @param readable the accounts the member reads as a whole
     * @return the funds, with their accounts
     */
    public List<ReadableFund> readableFunds(StationSession session, List<ReadableAccount> readable) {
        var whole = readable.stream()
                .collect(Collectors.toMap(each -> each.account().id(), ReadableAccount::access));
        var loaded = new HashMap<Integer, FinanceAccount>();
        return funds.findAccessBy(session.stationId(), session.member().id()).stream()
                .filter(access ->
                        grantsMore(access.access(), whole.get(access.fund().accountId())))
                .map(access -> new ReadableFund(
                        loaded.computeIfAbsent(access.fund().accountId(), id -> accounts.findById(id)
                                .orElseThrow()),
                        access.fund(),
                        access.access()))
                .toList();
    }

    /**
     * Whether what a fund's own people grant goes beyond what the member may do with the whole account, as keeping
     * the books of one fund of an account they only read.
     */
    private static boolean grantsMore(AccountAccess fund, @Nullable AccountAccess whole) {
        if (whole == null) return true;
        return fund.books() && !whole.books();
    }

    /**
     * The fund a record of an account, such as a dues plan or an invoice, belongs to: the fund named, else the
     * account's first fund. A fund of another account is refused, and one that is archived takes no new record.
     *
     * @param accountId the account
     * @param named     the fund named, or null
     * @return the fund
     */
    public int fundOf(int accountId, @Nullable Integer named) {
        var fund = fundNamed(accountId, named);
        if (fund.archived()) throw FinanceRefusal.FUND_ARCHIVED.raise();
        return fund.id();
    }

    /**
     * A fund of an account, archived or not: the fund named, else the account's first fund. A fund of another account
     * is refused.
     *
     * @param accountId the account
     * @param named     the fund named, or null
     * @return the fund
     */
    public FinanceFund fundNamed(int accountId, @Nullable Integer named) {
        var parts = funds.findByAccount(accountId);
        if (parts.isEmpty()) throw FinanceRefusal.FUND_NOT_HERE.raise();
        int wanted = named != null ? named : parts.getFirst().id();
        return parts.stream()
                .filter(found -> found.id() == wanted)
                .findFirst()
                .orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise);
    }

    /**
     * The holder money on an account belongs to: the holder of the fund it sits in, else the account's holder.
     *
     * @param account the account
     * @param fundId  the fund, or null
     * @return the holder's id
     */
    public int holderOf(FinanceAccount account, @Nullable Integer fundId) {
        if (fundId == null) return account.holderId();
        return funds.findById(fundId).map(FinanceFund::holderId).orElse(account.holderId());
    }

    /**
     * The holders of an account and of its funds.
     *
     * @param account the account
     * @return the holders' ids
     */
    public Set<Integer> holdersOf(FinanceAccount account) {
        var holders = new HashSet<Integer>();
        holders.add(account.holderId());
        funds.findByAccount(account.id()).forEach(fund -> holders.add(fund.holderId()));
        return holders;
    }

    /**
     * The names of the funds of a station's accounts that have more than one fund. The only fund of an account is
     * the account itself to its readers, so naming it beside the account would only repeat it.
     *
     * @param stationId the station
     * @return the names by fund id
     */
    public Map<Integer, String> distinguishingFundNames(int stationId) {
        var byAccount = funds.findByStation(stationId).stream().collect(Collectors.groupingBy(FinanceFund::accountId));
        var names = new HashMap<Integer, String>();
        byAccount.values().stream()
                .filter(parts -> parts.size() > 1)
                .flatMap(List::stream)
                .forEach(fund -> names.put(fund.id(), fund.name()));
        return names;
    }

    /**
     * The first fund of an account, which money on it lands in where no fund is named.
     *
     * @param accountId the account
     * @return the fund, null for an account that is not there
     */
    public @Nullable Integer firstFundOf(int accountId) {
        var parts = funds.findByAccount(accountId);
        return parts.isEmpty() ? null : parts.getFirst().id();
    }

    /**
     * Whether a fund is archived and takes no new record.
     *
     * @param fundId the fund
     * @return true for an archived fund
     */
    public boolean fundArchived(int fundId) {
        return funds.findById(fundId).map(FinanceFund::archived).orElse(false);
    }

    /**
     * Refuses a fund that is not part of an account.
     *
     * @param accountId the account
     * @param fundId    the fund
     */
    public void requireFundOf(int accountId, int fundId) {
        funds.findById(fundId)
                .filter(fund -> fund.accountId() == accountId)
                .orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise);
    }

    /**
     * What a member reaches of the station's finances: the accounts as a whole and the funds on their own.
     *
     * @param session the member
     * @return the reach
     */
    public FinanceReach reachOf(StationSession session) {
        var readable = readable(session);
        var accounts = new HashMap<Integer, AccountAccess>();
        readable.forEach(each -> accounts.put(each.account().id(), each.access()));
        var reached = new HashMap<Integer, AccountAccess>();
        readableFunds(session, readable).forEach(fund -> reached.put(fund.fund().id(), fund.access()));
        return new FinanceReach(Map.copyOf(accounts), Map.copyOf(reached));
    }

    /**
     * One fund of an account the caller reads, through the whole account or through the fund's own people.
     *
     * @param session   the caller
     * @param accountId the account
     * @param fundId    the fund
     * @return the account, narrowed to that fund, with the caller's access to it
     */
    public ReadableAccount requireReadableFund(StationSession session, int accountId, int fundId) {
        var account = accounts.findById(accountId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
        var fund = funds.findById(fundId)
                .filter(found -> found.accountId() == accountId)
                .orElse(null);
        if (fund == null) {
            if (accessOf(account, session.member().id()).reads()) throw FinanceRefusal.FUND_NOT_HERE.raise();
            throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
        }
        var access = fundAccessOf(account, fund, session.member().id());
        if (!access.reads()) throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
        return new ReadableAccount(account, access, fund.id());
    }

    /**
     * An account of the caller's station, whatever the caller may do on it, for a feature that vouches for the account
     * itself, such as a setting a bookkeeper of the account chose.
     *
     * @param session   the caller
     * @param accountId the account
     * @return the account
     */
    public FinanceAccount requireAccountHere(StationSession session, int accountId) {
        return accounts.findById(accountId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
    }

    /**
     * The account a caller books on, for a booking on one fund of it: whoever keeps the books of the whole account
     * books on every fund, the people of a fund on that fund only. A fund left out means the account's first fund.
     *
     * @param session   the caller
     * @param accountId the account
     * @param fundId    the fund, or null
     * @return the account, narrowed to the fund for the people of a fund only
     */
    public ReadableAccount requireBookkeeperOfFund(StationSession session, int accountId, @Nullable Integer fundId) {
        var readable = accounts.findById(accountId)
                .filter(found -> found.stationId() == session.stationId())
                .map(account -> new ReadableAccount(
                        account, accessOf(account, session.member().id())))
                .orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
        if (readable.access().books()) return readable;
        var parts = funds.findByAccount(accountId);
        Integer target = fundId != null
                ? fundId
                : parts.isEmpty() ? null : parts.getFirst().id();
        if (target == null) {
            if (!readable.access().reads()) throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
            throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        }
        var narrowed = requireReadableFund(session, accountId, target);
        if (!narrowed.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        return narrowed;
    }

    /**
     * What a member may do on an account.
     *
     * @param account  the account, of the member's station
     * @param memberId the member
     * @return the access, {@link AccountAccess#NONE} when they are named in neither audience and the account is
     *     not open to every member
     */
    public AccountAccess accessOf(FinanceAccount account, int memberId) {
        if (restrictions.restrictedTo(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, account.id(), memberId)) {
            return AccountAccess.BOOKKEEPER;
        }
        if (account.openToMembers()
                || restrictions.restrictedTo(RestrictionType.FINANCE_ACCOUNT_VIEWERS, account.id(), memberId)) {
            return AccountAccess.VIEWER;
        }
        return AccountAccess.NONE;
    }

    /**
     * The accounts of the caller's station they read, with what they may do on each.
     *
     * @param session the caller
     * @return the accounts, archived ones last
     */
    public List<ReadableAccount> readable(StationSession session) {
        return accounts.findReadableBy(session.stationId(), session.member().id());
    }

    /**
     * An account of the caller's station they read.
     *
     * @param session   the caller
     * @param accountId the account
     * @return the account with their access
     */
    public ReadableAccount requireReadable(StationSession session, int accountId) {
        var account = accounts.findById(accountId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
        var access = accessOf(account, session.member().id());
        if (!access.reads()) throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
        return new ReadableAccount(account, access);
    }

    /**
     * Refuses a caller who keeps the books of no account of their station. The address book and members'
     * bank details are theirs to read, because they are the ones who pay.
     *
     * @param session the caller
     */
    public void requireKeepsBooks(StationSession session) {
        if (!keepsWholeBooks(session)) throw FinanceRefusal.KEEPS_NO_BOOKS.raise();
    }

    /**
     * Whether the caller keeps the books of a whole account of their station.
     *
     * @param session the caller
     * @return true when they do
     */
    public boolean keepsWholeBooks(StationSession session) {
        return readable(session).stream().anyMatch(account -> account.access().books());
    }

    /**
     * Refuses a caller who keeps the books of no account and of no fund of their station. Whoever keeps the books of
     * one fund reaches the address book and members' bank details, as far as {@link FinanceBankReads} lets them read,
     * and the members a payment names, because they pay that fund's invoices; changing the address book stays with the
     * keepers of whole accounts.
     *
     * @param session the caller
     */
    public void requirePays(StationSession session) {
        var readable = readable(session);
        boolean keepsBooks =
                readable.stream().anyMatch(account -> account.access().books())
                        || readableFunds(session, readable).stream()
                                .anyMatch(fund -> fund.access().books());
        if (!keepsBooks) throw FinanceRefusal.KEEPS_NO_BOOKS.raise();
    }

    /**
     * Whether the caller sorts the station's invoice inbox: they set up the finances or keep the books of an
     * account.
     *
     * @param session the caller
     * @return true when they sort the inbox
     */
    public boolean sortsInbox(StationSession session) {
        return sortsInbox(session, readable(session));
    }

    /**
     * Whether the caller sorts the station's invoice inbox, given the accounts they read.
     *
     * @param session  the caller
     * @param readable the accounts of the caller's station they read
     * @return true when they hold {@link StationPermission#FINANCE_MANAGER} or keep the books of one of them
     */
    static boolean sortsInbox(StationSession session, List<ReadableAccount> readable) {
        return session.hasPermission(StationPermission.FINANCE_MANAGER)
                || readable.stream().anyMatch(account -> account.access().books());
    }

    /**
     * An account of the caller's station they keep the books of.
     *
     * @param session   the caller
     * @param accountId the account
     * @return the account
     */
    public FinanceAccount requireBookkeeper(StationSession session, int accountId) {
        var readable = requireReadable(session, accountId);
        if (!readable.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        return readable.account();
    }
}
