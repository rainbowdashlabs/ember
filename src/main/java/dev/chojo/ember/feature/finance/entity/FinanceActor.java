/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Who acts on a station's finances, read once for a request: a member of the station, or the people of a partner
 * station an account, a fund or a budget is shared with. It holds what they reach and what they may do beyond it.
 *
 * <p>A member reaches the accounts they read or keep the books of as a whole, and the funds whose own people they
 * are where those grant more than the whole account does. The people of a partner station reach what is shared with
 * it, own the budgets given to it, and never sort the inbox or read the plan for holding a permission.
 *
 * @param stationId    the station whose finances are acted on
 * @param memberId     the member acting, or null for the people of a partner station
 * @param manager      whether they hold the finance manager permission
 * @param accounts     the accounts they reach as a whole, with their access
 * @param funds        the funds they reach without reaching the whole account, with their access
 * @param ownedBudgets the budgets they own; for a partner station, the budgets given to it
 * @param sortsInbox   whether they sort the invoices in the inbox without an account
 * @param readsPlan    whether they read the budget plan for holding the permission to
 * @param changedBy    who is recorded in the change log for what they change
 */
public record FinanceActor(
        int stationId,
        @Nullable Integer memberId,
        boolean manager,
        List<ReadableAccount> accounts,
        List<ReadableFund> funds,
        Set<Integer> ownedBudgets,
        boolean sortsInbox,
        boolean readsPlan,
        ChangeActor changedBy) {

    /**
     * The people of a partner station, acting on what is shared with it.
     *
     * @param stationId the station whose finances are shared
     * @param accounts  the accounts shared whole, with the access the share grants
     * @param funds     the funds shared on their own, with the access the share grants
     * @param given     the budgets given to the partner station
     * @param changedBy the partner's person as the change log records them
     * @return the actor
     */
    public static FinanceActor ofPartner(
            int stationId,
            List<ReadableAccount> accounts,
            List<ReadableFund> funds,
            Collection<Integer> given,
            ChangeActor changedBy) {
        return new FinanceActor(
                stationId,
                null,
                false,
                List.copyOf(accounts),
                List.copyOf(funds),
                Set.copyOf(given),
                false,
                false,
                changedBy);
    }

    /**
     * The same actor, recorded in the change log as someone else, such as a partner's person named by the call.
     *
     * @param actor who the change log records
     * @return the actor
     */
    public FinanceActor by(ChangeActor actor) {
        return new FinanceActor(
                stationId, memberId, manager, accounts, funds, ownedBudgets, sortsInbox, readsPlan, actor);
    }

    /**
     * Whether the people of a partner station act, rather than a member of the station.
     *
     * @return true for a partner station
     */
    public boolean partner() {
        return memberId == null;
    }

    /**
     * What they reach, by account and by fund.
     *
     * @return the reach
     */
    public FinanceReach reach() {
        var whole = new HashMap<Integer, AccountAccess>();
        accounts.forEach(each -> whole.put(each.account().id(), each.access()));
        var own = new HashMap<Integer, AccountAccess>();
        funds.forEach(each -> own.put(each.fund().id(), each.access()));
        return new FinanceReach(Map.copyOf(whole), Map.copyOf(own));
    }

    /**
     * The accounts they reach as a whole.
     *
     * @return their ids
     */
    public Set<Integer> accountIds() {
        return accounts.stream().map(each -> each.account().id()).collect(Collectors.toSet());
    }

    /**
     * The funds they reach on their own.
     *
     * @return their ids
     */
    public Set<Integer> fundIds() {
        return funds.stream().map(each -> each.fund().id()).collect(Collectors.toSet());
    }

    /**
     * The accounts whose books they keep as a whole.
     *
     * @return their ids
     */
    public Set<Integer> keptAccountIds() {
        return accounts.stream()
                .filter(each -> each.access().books())
                .map(each -> each.account().id())
                .collect(Collectors.toSet());
    }

    /**
     * An account they reach as a whole.
     *
     * @param accountId the account
     * @return the account with their access, empty when they do not reach it whole
     */
    public Optional<ReadableAccount> account(int accountId) {
        return accounts.stream()
                .filter(each -> each.account().id() == accountId)
                .findFirst();
    }

    /**
     * An account whose books they keep as a whole, or of whose fund named they keep the books. An account they reach
     * neither whole nor through any fund is refused as not being there.
     *
     * @param accountId the account
     * @param fundId    the fund a record of the account belongs to, or null
     * @return the account
     */
    public FinanceAccount requireKept(int accountId, @Nullable Integer fundId) {
        var kept = kept(accountId, fundId);
        if (kept.isPresent()) return kept.get();
        if (account(accountId).isEmpty()
                && funds.stream().noneMatch(each -> each.account().id() == accountId)) {
            throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
        }
        throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
    }

    /**
     * Whether they keep the books of an account as a whole, or of the fund named of it.
     *
     * @param accountId the account
     * @param fundId    the fund a record of the account belongs to, or null
     * @return true where {@link #requireKept(int, Integer)} passes
     */
    public boolean mayKeep(int accountId, @Nullable Integer fundId) {
        return kept(accountId, fundId).isPresent();
    }

    /**
     * The account they keep the books of as a whole, or of the fund named of it.
     *
     * @param accountId the account
     * @param fundId    the fund a record of the account belongs to, or null
     * @return the account, empty where {@link #requireKept(int, Integer)} refuses
     */
    public Optional<FinanceAccount> kept(int accountId, @Nullable Integer fundId) {
        var whole = account(accountId);
        if (whole.isPresent() && whole.get().access().books())
            return Optional.of(whole.get().account());
        return funds.stream()
                .filter(each -> each.account().id() == accountId)
                .filter(each -> fundId != null
                        && each.fund().id() == fundId
                        && each.access().books())
                .findFirst()
                .map(ReadableFund::account);
    }

    /**
     * Whether they keep the books of any account as a whole or of any fund, which is where an invoice can be let out
     * of the inbox to.
     *
     * @return true when they keep some books
     */
    public boolean keepsAnyBooks() {
        return accounts.stream().anyMatch(each -> each.access().books())
                || funds.stream().anyMatch(each -> each.access().books());
    }

    /**
     * Refuses an invoice they may not handle: one in the inbox without an account needs somebody sorting the inbox,
     * one on an account a keeper of its books or of its fund's.
     *
     * @param invoice the invoice
     */
    public void requireHandles(FinanceInvoice invoice) {
        if (mayHandle(invoice)) return;
        Integer accountId = invoice.accountId();
        if (accountId == null) throw FinanceRefusal.INVOICE_NOT_YOURS.raise();
        requireKept(accountId, invoice.fundId());
    }

    /**
     * Whether they may handle an invoice: one in the inbox without an account as somebody sorting the inbox, one on
     * an account as a keeper of its books or of its fund's.
     *
     * @param invoice the invoice
     * @return true where {@link #requireHandles(FinanceInvoice)} passes
     */
    public boolean mayHandle(FinanceInvoice invoice) {
        Integer accountId = invoice.accountId();
        return accountId == null ? sortsInbox : mayKeep(accountId, invoice.fundId());
    }
}
