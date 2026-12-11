/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who reads which entries of the change log, per kind of entry. */
class ChangeReadersTest {
    private static final int ACCOUNT = 4;
    private static final int OTHER_ACCOUNT = 5;
    private static final int MEMBER = 30;
    private static final int BUDGET = 8;
    private static final int HOLDER = 2;

    /** Bookings go to the readers of their account, whatever they may do there. */
    @Test
    void bookingsGoToTheAccountsReaders() {
        var entry = entry(ChangeSubject.BOOKING, ACCOUNT, null, null);

        assertTrue(readers(false, AccountAccess.VIEWER, ACCOUNT).reads(entry, false));
        assertFalse(readers(false, AccountAccess.BOOKKEEPER, OTHER_ACCOUNT).reads(entry, false));
        assertFalse(readers(true, AccountAccess.NONE, OTHER_ACCOUNT).reads(entry, false));
    }

    /** An entry kept on no account goes to whoever reaches its subject. */
    @Test
    void anEntryOnNoAccountGoesToWhoeverReachesItsSubject() {
        var entry = entry(ChangeSubject.INVOICE, null, null, null);
        var reader = readers(false, AccountAccess.NONE, OTHER_ACCOUNT);

        assertTrue(reader.reads(entry, true));
        assertFalse(reader.reads(entry, false));
    }

    /** Setup entries go to finance managers and the whole account's bookkeepers, never to its viewers. */
    @Test
    void setupGoesToManagersAndBookkeepers() {
        var entry = entry(ChangeSubject.FUND, ACCOUNT, null, null);

        assertTrue(readers(true, AccountAccess.NONE, OTHER_ACCOUNT).reads(entry, false));
        assertTrue(readers(false, AccountAccess.BOOKKEEPER, ACCOUNT).reads(entry, false));
        assertFalse(readers(false, AccountAccess.VIEWER, ACCOUNT).reads(entry, false));
        assertFalse(readers(false, AccountAccess.BOOKKEEPER, OTHER_ACCOUNT).reads(entry, false));
    }

    /** Budget entries go to finance managers and the budget's owners. */
    @Test
    void budgetsGoToManagersAndOwners() {
        var entry = entry(ChangeSubject.BUDGET, ACCOUNT, BUDGET, null);

        assertTrue(readers(true, AccountAccess.NONE, OTHER_ACCOUNT).reads(entry, false));
        assertTrue(owner().reads(entry, false));
        assertFalse(readers(false, AccountAccess.BOOKKEEPER, ACCOUNT).reads(entry, false));
    }

    /**
     * Address book entries and bank details go to whoever keeps the books of a whole account; a member also reads the
     * entries on their own bank details, and nobody else's.
     */
    @Test
    void bankDetailsGoToBookkeepersAndTheirMember() {
        var own = entry(ChangeSubject.MEMBER_BANK, null, null, MEMBER);
        var others = entry(ChangeSubject.MEMBER_BANK, null, null, MEMBER + 1);
        var counterparty = entry(ChangeSubject.COUNTERPARTY, null, null, null);
        var member = readers(false, AccountAccess.NONE, OTHER_ACCOUNT);
        var bookkeeper = readers(false, AccountAccess.BOOKKEEPER, OTHER_ACCOUNT);

        assertTrue(member.reads(own, false));
        assertFalse(member.reads(others, false));
        assertFalse(member.reads(counterparty, false));
        assertTrue(bookkeeper.reads(others, false));
        assertTrue(bookkeeper.reads(counterparty, false));
        assertFalse(readers(false, AccountAccess.VIEWER, ACCOUNT).reads(counterparty, false));
        assertFalse(readers(true, AccountAccess.NONE, OTHER_ACCOUNT).reads(others, false));
    }

    /** Reads of bank details go to whoever keeps the books of a whole account, wherever they are recorded. */
    @Test
    void readsOfBankDetailsGoToBookkeepers() {
        var viewed = new FinanceChange(
                1,
                ACCOUNT,
                null,
                null,
                ChangeSubject.MEMBER_BANK,
                2,
                MEMBER,
                null,
                null,
                null,
                ChangeAction.VIEWED,
                ChangeActorKind.MEMBER,
                "Kurt Keeper",
                "",
                "",
                null,
                null,
                Instant.EPOCH);

        assertTrue(readers(false, AccountAccess.BOOKKEEPER, OTHER_ACCOUNT).reads(viewed, false));
        assertFalse(readers(false, AccountAccess.VIEWER, ACCOUNT).reads(viewed, false));
        assertFalse(readers(false, AccountAccess.NONE, OTHER_ACCOUNT).reads(viewed, false));
    }

    /**
     * A holder's entries go to the bookkeepers of its accounts, a category's to the bookkeepers of any account, and
     * both to finance managers.
     */
    @Test
    void holdersAndCategoriesGoToTheirBookkeepers() {
        var holder = entry(ChangeSubject.HOLDER, null, null, null);
        var category = entry(ChangeSubject.CATEGORY, null, null, null);
        var ownHolder = readers(false, AccountAccess.BOOKKEEPER, ACCOUNT);
        var viewer = readers(false, AccountAccess.VIEWER, ACCOUNT);

        assertTrue(ownHolder.reads(holder, false));
        assertTrue(ownHolder.reads(category, false));
        assertFalse(viewer.reads(holder, false));
        assertFalse(viewer.reads(category, false));
        assertTrue(readers(true, AccountAccess.NONE, OTHER_ACCOUNT).reads(holder, false));
    }

    private static ChangeReaders readers(boolean manager, AccountAccess access, int accountId) {
        var accounts = access == AccountAccess.NONE
                ? List.<ReadableAccount>of()
                : List.of(new ReadableAccount(account(accountId), access));
        return ChangeReaders.of(actor(manager, accounts, Set.of()));
    }

    private static ChangeReaders owner() {
        return ChangeReaders.of(actor(false, List.of(), Set.of(BUDGET)));
    }

    private static FinanceActor actor(boolean manager, List<ReadableAccount> accounts, Set<Integer> owned) {
        return new FinanceActor(
                1,
                MEMBER,
                manager,
                accounts,
                List.of(),
                owned,
                false,
                false,
                new ChangeActor.Member(MEMBER, "Mia Member"));
    }

    private static FinanceAccount account(int id) {
        return new FinanceAccount(
                id, 1, HOLDER, "Giro", AccountKind.BANK, null, null, null, false, false, Instant.EPOCH);
    }

    private static FinanceChange entry(
            ChangeSubject subject,
            @Nullable Integer accountId,
            @Nullable Integer budgetId,
            @Nullable Integer subjectMemberId) {
        return new FinanceChange(
                1,
                accountId,
                null,
                budgetId,
                subject,
                2,
                subjectMemberId,
                null,
                null,
                null,
                ChangeAction.CHANGED,
                ChangeActorKind.MEMBER,
                "Kurt Keeper",
                "",
                "",
                null,
                null,
                Instant.EPOCH);
    }
}
