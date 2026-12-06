/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.service;

import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.Station;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * An account and two categories at one station, for the rules that file into the finance inbox.
 *
 * @param stationId the station they belong to
 * @param account   a cash box
 * @param expense   a category taking spending
 * @param income    a category taking income
 */
record FinanceFixture(int stationId, FinanceAccount account, FinanceCategory expense, FinanceCategory income) {
    private static final AtomicInteger NAMES = new AtomicInteger();
    private static final FinanceAccountRepository ACCOUNTS = new FinanceAccountRepository();
    private static final FinanceCategoryRepository CATEGORIES = new FinanceCategoryRepository();

    /**
     * Sets up a fresh account and fresh categories at a station; names never repeat, so a station can have
     * several.
     *
     * @param station the station
     * @return what was set up
     */
    static FinanceFixture at(Station station) {
        int name = NAMES.incrementAndGet();
        var holder = new FinanceHolderRepository()
                .create(
                        station.id(),
                        new HolderDraft(
                                "Verein " + name, null, null, null, null, null, null, null, null, null, null, null));
        var account = ACCOUNTS.create(
                station.id(),
                new AccountDraft(holder.id(), "Kasse " + name, AccountKind.CASH, null, null, null, false));
        var expense =
                CATEGORIES.create(station.id(), new CategoryDraft(null, "Ausgaben " + name, CategoryDirection.EXPENSE));
        var income =
                CATEGORIES.create(station.id(), new CategoryDraft(null, "Einnahmen " + name, CategoryDirection.INCOME));
        return new FinanceFixture(station.id(), account, expense, income);
    }

    /**
     * Makes a member the one bookkeeper of the account.
     *
     * @param restrictions the restriction service of the test
     * @param memberId     the member
     * @return this fixture
     */
    FinanceFixture keptBy(RestrictionService restrictions, int memberId) {
        restrictions.setAudience(
                RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS,
                account.id(),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(memberId), RestrictionMode.AND));
        return this;
    }

    /** Archives the account and both categories. */
    void archive() {
        ACCOUNTS.setArchived(account.id(), true);
        CATEGORIES.setArchived(expense.id(), true);
        CATEGORIES.setArchived(income.id(), true);
    }
}
