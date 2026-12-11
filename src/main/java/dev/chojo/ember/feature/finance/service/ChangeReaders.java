/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Objects;

/**
 * Who reads an entry of the change log. Entries on bookings, claims, invoices, reimbursements and statements go to
 * the readers of their account or fund; an entry kept on no account goes to whoever reaches its subject. Setup
 * entries go to finance managers and to whoever keeps the books of the whole account they concern: an account, fund or
 * share entry its account's, a holder entry any account of that holder's, and a category, which every account books
 * on, any whole account's. Budget entries go to finance managers and the budget's owners. Address book entries and
 * members' bank details go to whoever keeps the books of a whole account, and a member also reads the entries on
 * their own bank details. A read of bank details, which only address book and bank entries record, goes to whoever
 * keeps the books of a whole account, whatever it is recorded on.
 *
 * @param actor the reader
 * @param reach what the reader reaches of the accounts and funds
 */
public record ChangeReaders(FinanceActor actor, FinanceReach reach) {

    /**
     * The rules for one reader.
     *
     * @param actor the reader
     * @return the rules
     */
    public static ChangeReaders of(FinanceActor actor) {
        return new ChangeReaders(actor, actor.reach());
    }

    /**
     * Whether the reader reads an entry.
     *
     * @param entry          the entry
     * @param subjectReached whether the reader reaches the entry's subject itself, which decides an entry kept on no
     *                       account
     * @return true when the entry is shown to them
     */
    public boolean reads(FinanceChange entry, boolean subjectReached) {
        Integer accountId = entry.accountId();
        if (entry.action() == ChangeAction.VIEWED) return keepsWholeBooks();
        return switch (entry.subject()) {
            case COUNTERPARTY -> keepsWholeBooks();
            case MEMBER_BANK -> keepsWholeBooks() || Objects.equals(entry.subjectMemberId(), actor.memberId());
            case ACCOUNT, SHARE, FUND -> actor.manager() || keepsWholeBooksOf(accountId);
            case HOLDER -> actor.manager() || keepsWholeBooksOfHolder(entry.subjectId());
            case CATEGORY -> actor.manager() || keepsWholeBooks();
            case BUDGET ->
                actor.manager()
                        || (entry.budgetId() != null && actor.ownedBudgets().contains(entry.budgetId()));
            default -> accountId == null ? subjectReached : reach.reads(accountId, entry.fundId());
        };
    }

    private boolean keepsWholeBooks() {
        return actor.accounts().stream().anyMatch(account -> account.access().books());
    }

    private boolean keepsWholeBooksOfHolder(@Nullable Integer holderId) {
        return holderId != null
                && actor.accounts().stream()
                        .anyMatch(account ->
                                account.access().books() && account.account().holderId() == holderId);
    }

    /**
     * Whether the reader keeps the books of every one of some accounts as a whole, which a document concerning them
     * asks of its readers.
     *
     * @param accountIds the accounts
     * @return true when they keep all of those books
     */
    public boolean keepsWholeBooksOfAll(Collection<Integer> accountIds) {
        return accountIds.stream().allMatch(this::keepsWholeBooksOf);
    }

    private boolean keepsWholeBooksOf(Integer accountId) {
        return accountId != null
                && actor.accounts().stream()
                        .anyMatch(account -> account.account().id() == accountId
                                && account.access().books());
    }
}
