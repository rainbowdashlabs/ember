/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinancePartnerAccount;
import dev.chojo.ember.feature.finance.entity.FinanceRoles;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * A member's roles in the finances follow the rules the finance services apply: the accounts they read or keep,
 * here or shared by a partner station, the budgets they own, and who the station opens its budget plan to. A
 * member without the permission to read the plan, a guardian for one, finds it closed however the station opens
 * it.
 */
class FinanceRolesServiceTest extends RepositoryTestBase {
    private static final FinanceAccountRepository FINANCE_ACCOUNTS = new FinanceAccountRepository();
    private static final FinanceCategoryRepository CATEGORY_REPO = new FinanceCategoryRepository();
    private static final FinancePartnerService PARTNERS = mock(FinancePartnerService.class);
    private static final List<Account> ACCOUNTS = new ArrayList<>();

    private static FinanceRolesService roles;
    private static FinanceBudgetService budgets;
    private static FinanceCategoryService categories;
    private static FinanceSetupService setup;
    private static Station station;
    private static StationMember manager;

    @BeforeAll
    static void setup() {
        var access = new FinanceAccessService(
                FINANCE_ACCOUNTS, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        roles = new FinanceRolesService(access, PARTNERS, new FinanceBudgetRepository(), CATEGORY_REPO);
        budgets = new FinanceBudgetService(
                new FinanceBudgetRepository(),
                CATEGORY_REPO,
                FINANCE_ACCOUNTS,
                new FinanceBookingRepository(),
                access,
                restrictionService,
                stationRepo,
                financeChanges());
        categories = new FinanceCategoryService(
                CATEGORY_REPO,
                new FinanceBudgetRepository(),
                new FinanceBookingRepository(),
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                FINANCE_ACCOUNTS,
                new FinanceBookingRepository(),
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        station = stationRepo.create("Finance Roles Station");
        manager = member("roles-manager@test.com");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        ACCOUNTS.forEach(account -> accountRepo.delete(account.id()));
    }

    @BeforeEach
    void noPartner() {
        reset(PARTNERS);
        when(PARTNERS.reached(any(), any())).thenReturn(List.of());
        when(PARTNERS.sharingPartners(anyInt())).thenReturn(List.of());
    }

    /** Somebody with no role in the finances has none of them. */
    @Test
    void aMemberWithoutARoleHasNone() {
        assertEquals(none(), roles.rolesOf(stationSession(member("roles-nobody@test.com"))));
    }

    /** Reading an account opens the accounts and the plan; keeping its books also the bookkeeping and the inbox. */
    @Test
    void readersAndBookkeepersOfAnAccount() {
        var viewer = member("roles-viewer@test.com");
        var keeper = member("roles-keeper@test.com");
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        setup.createAccount(
                station.id(),
                new AccountDraft(holder.id(), "Kasse", AccountKind.CASH, null, null, null, false),
                only(keeper),
                only(viewer),
                SYSTEM_ACTOR);

        assertEquals(
                new FinanceRoles(true, true, false, false, true, false, false, false),
                roles.rolesOf(stationSession(viewer)));
        assertEquals(
                new FinanceRoles(true, true, true, false, true, false, true, true),
                roles.rolesOf(stationSession(keeper)));
    }

    /** Owning a budget opens the plan without reading an account. */
    @Test
    void anOwnerOfABudget() {
        var owner = member("roles-owner@test.com");
        var category =
                categories.create(station.id(), new CategoryDraft(null, "Roles Camp", CategoryDirection.EXPENSE));
        budgets.create(
                financeActor(stationSession(manager, StationPermission.FINANCE_MANAGER)),
                new BudgetDraft(category.id(), null, null, null, 2026, 1000, 0, only(owner)));

        assertEquals(
                new FinanceRoles(false, false, false, true, true, false, false, false),
                roles.rolesOf(stationSession(owner)));
    }

    /**
     * The plan is open to a member allowed to read it only while the station opens it to its members, and to a
     * finance manager always, who sorts the inbox as well.
     */
    @Test
    void readersOfThePlanAndFinanceManagers() {
        var reader = stationSession(member("roles-plan@test.com"), StationPermission.FINANCE_BUDGET_READ);
        var guardian = stationSession(member("roles-guardian@test.com"));

        assertEquals(none(), roles.rolesOf(reader));
        try {
            for (var visibility : List.of(BudgetVisibility.MEMBERS, BudgetVisibility.PUBLIC)) {
                categories.saveSettings(station.id(), 1, visibility);
                assertEquals(planOnly(), roles.rolesOf(reader));
                assertEquals(none(), roles.rolesOf(guardian));
            }
        } finally {
            categories.saveSettings(station.id(), 1, BudgetVisibility.ACCOUNT_READERS);
        }
        assertEquals(
                new FinanceRoles(false, false, false, false, true, false, true, true),
                roles.rolesOf(
                        stationSession(member("roles-manager-only@test.com"), StationPermission.FINANCE_MANAGER)));
    }

    /**
     * An account a partner station shares, and a budget it gives, open the accounts and the plan; keeping the books
     * of a shared account is no bookkeeping here, since the inbox, the address book and the documents are the
     * station's own.
     */
    @Test
    void sharedAccountsAndGivenBudgets() {
        var partner = mock(FederationPartner.class);
        var shared = mock(FinancePartnerAccount.class);
        var keeper = stationSession(member("roles-partner-keeper@test.com"));
        for (var access : List.of(AccountAccess.VIEWER, AccountAccess.BOOKKEEPER)) {
            when(PARTNERS.reached(any(), any()))
                    .thenReturn(List.of(new FinancePartnerService.Reached(partner, shared, access)));
            assertEquals(new FinanceRoles(true, false, false, false, true, false, false, false), roles.rolesOf(keeper));
        }

        when(PARTNERS.reached(any(), any())).thenReturn(List.of());
        when(PARTNERS.sharingPartners(anyInt())).thenReturn(List.of(partner));
        when(PARTNERS.ownedBudgets(any(), anyInt())).thenReturn(List.of(4));
        assertEquals(new FinanceRoles(false, false, false, true, true, false, false, false), roles.rolesOf(keeper));
    }

    private static FinanceRoles none() {
        return new FinanceRoles(false, false, false, false, false, false, false, false);
    }

    private static FinanceRoles planOnly() {
        return new FinanceRoles(false, false, false, false, true, false, false, false);
    }

    private static StationMember member(String email) {
        var account = accountRepo.create(email, "Rolf", "Roles");
        ACCOUNTS.add(account);
        return stationMemberRepo.create(station.id(), account.id());
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }
}
