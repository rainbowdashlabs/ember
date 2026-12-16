/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.FinanceRoles;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Works out a member's {@link FinanceRoles} from the same rules the finance services apply: the accounts they
 * read through {@link FinanceAccessService}, the accounts partner stations share with them, the budgets they own
 * here and at partner stations, and who the station opens its budget plan to. Keeping books counts the station's
 * own accounts only, as the inbox, the reimbursements, the address book and the documents do. Everything is read
 * from this installation's database; no partner station is asked.
 */
@Singleton
public class FinanceRolesService {
    private final FinanceAccessService access;
    private final FinancePartnerService partners;
    private final FinanceBudgetRepository budgets;
    private final FinanceCategoryRepository categories;

    @Inject
    public FinanceRolesService(
            FinanceAccessService access,
            FinancePartnerService partners,
            FinanceBudgetRepository budgets,
            FinanceCategoryRepository categories) {
        this.access = access;
        this.partners = partners;
        this.budgets = budgets;
        this.categories = categories;
    }

    /**
     * The roles of a member in their station's finances.
     *
     * @param session the member
     * @return their roles
     */
    public FinanceRoles rolesOf(StationSession session) {
        int stationId = session.stationId();
        int memberId = session.member().id();
        var readable = access.readable(session);
        var sharing = partners.sharingPartners(stationId);
        var reached = partners.reached(session, sharing);
        var funds = access.readableFunds(session);
        boolean readsStationAccount = !readable.isEmpty() || !funds.isEmpty();
        boolean readsAccount = readsStationAccount || !reached.isEmpty();
        boolean keepsBooks =
                readable.stream().anyMatch(account -> account.access().books());
        boolean keepsFundBooks = funds.stream().anyMatch(fund -> fund.access().books());
        boolean ownsBudget = !budgets.ownedBy(stationId, memberId).isEmpty()
                || sharing.stream().anyMatch(partner -> !partners.ownedBudgets(partner, memberId)
                        .isEmpty());
        boolean readsBudgetPlan = readsAccount
                || ownsBudget
                || session.hasPermission(StationPermission.FINANCE_MANAGER)
                || (session.hasPermission(StationPermission.FINANCE_BUDGET_READ)
                        && categories.settings(stationId).budgetVisibility().openToMembers());
        boolean sortsInbox = FinanceAccessService.sortsInbox(session, readable);
        return new FinanceRoles(
                readsAccount,
                readsStationAccount,
                keepsBooks,
                ownsBudget,
                readsBudgetPlan,
                keepsFundBooks,
                sortsInbox,
                sortsInbox || keepsBooks || keepsFundBooks);
    }
}
