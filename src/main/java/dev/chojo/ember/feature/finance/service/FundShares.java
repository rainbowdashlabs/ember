/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;

import java.util.List;
import java.util.Map;

/**
 * The opening shares of an account's funds. The account's opening is the sum of its funds' shares, and the first fund
 * holds what the others leave: a share given to another fund leaves the first fund, one given back returns to it, and
 * an opening entered for the whole account leaves the rest to the first fund. Every caller holds the account's lock.
 */
final class FundShares {
    private final FinanceFundRepository funds;
    private final FinanceAccountRepository accounts;
    private final FinanceHolderRepository holders;
    private final FinanceChangeLog changes;

    /**
     * Creates the rules over the stores they change.
     *
     * @param funds    the funds
     * @param accounts the accounts, whose opening follows the shares
     * @param holders  the holders, named in the change log
     * @param changes  the change log
     */
    FundShares(
            FinanceFundRepository funds,
            FinanceAccountRepository accounts,
            FinanceHolderRepository holders,
            FinanceChangeLog changes) {
        this.funds = funds;
        this.accounts = accounts;
        this.holders = holders;
        this.changes = changes;
    }

    /**
     * Moves an opening share between the first fund of an account and another one, so the account's opening stays as
     * entered. More than the first fund holds at the start is refused.
     *
     * @param parts the funds of the account, the first one first
     * @param taken what the other fund takes at the start, negative for what it gives back
     */
    void takeFromFirst(List<FinanceFund> parts, long taken) {
        if (taken == 0) return;
        var first = parts.getFirst();
        long left = first.openingBalanceCents() - taken;
        if (taken > 0 && left < 0) throw FinanceRefusal.FUND_SHARE_BEYOND_FIRST.raise();
        FinanceAmounts.requireWithinLimit(left);
        funds.update(first.id(), first.holderId(), first.name(), left);
    }

    /**
     * Gives the share of a fund that goes back to the first fund of its account, whatever the first fund holds then, so
     * removing a fund is never refused for what the first fund holds.
     *
     * @param parts    the funds of the account, the first one first
     * @param returned the share of the fund that goes
     */
    void giveBackToFirst(List<FinanceFund> parts, long returned) {
        if (returned == 0) return;
        var first = parts.getFirst();
        long left = first.openingBalanceCents() + returned;
        FinanceAmounts.requireWithinLimit(left);
        funds.update(first.id(), first.holderId(), first.name(), left);
    }

    /**
     * Opens an account with a balance: the first fund takes what the other funds' shares leave of it, and its change is
     * recorded. With several funds, a balance below the other shares is refused; a single fund holds the whole
     * balance, an overdrawn one included.
     *
     * @param stationId the station of the account
     * @param accountId the account
     * @param balance   what the account held at the start
     * @param actor     who opens it
     */
    void openWith(int stationId, int accountId, long balance, ChangeActor actor) {
        var parts = funds.findByAccount(accountId);
        if (parts.isEmpty()) return;
        var first = parts.getFirst();
        long others = parts.stream()
                .skip(1)
                .mapToLong(FinanceFund::openingBalanceCents)
                .sum();
        long rest = balance - others;
        if (parts.size() > 1 && rest < 0) throw FinanceRefusal.FUND_SHARE_BEYOND_FIRST.raise();
        FinanceAmounts.requireWithinLimit(rest);
        if (rest == first.openingBalanceCents()) return;
        funds.update(first.id(), first.holderId(), first.name(), rest);
        var changed = funds.findById(first.id()).orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise);
        changes.change(actor, entry(stationId, changed, ChangeAction.CHANGED), fields(first), fields(changed));
    }

    /**
     * What an account held at the start: the sum of its funds' shares.
     *
     * @param accountId the account
     * @return the opening balance
     */
    long total(int accountId) {
        return funds.findByAccount(accountId).stream()
                .mapToLong(FinanceFund::openingBalanceCents)
                .sum();
    }

    /**
     * Sets the account's opening balance to the sum of its funds' shares, keeping its day.
     *
     * @param accountId the account
     */
    void syncOpening(int accountId) {
        var opening = accounts.openingOf(accountId);
        accounts.setOpening(accountId, opening.openingOn(), total(accountId));
    }

    /**
     * A change of a fund as the log records it.
     *
     * @param stationId the station of the fund
     * @param fund      the fund
     * @param action    what was done
     * @return the entry, without fields
     */
    static ChangeEntry entry(int stationId, FinanceFund fund, ChangeAction action) {
        return ChangeEntry.of(stationId, ChangeSubject.FUND, fund.id(), action, fund.name())
                .on(fund.accountId(), action == ChangeAction.DELETED ? null : fund.id());
    }

    /**
     * The fields of a fund the log records: its name, its holder's name and its opening share.
     *
     * @param fund the fund
     * @return the fields
     */
    Map<String, Object> fields(FinanceFund fund) {
        String holder =
                holders.findById(fund.holderId()).map(FinanceHolder::name).orElse("");
        return Map.of("name", fund.name(), "holder", holder, "openingCents", fund.openingBalanceCents());
    }
}
