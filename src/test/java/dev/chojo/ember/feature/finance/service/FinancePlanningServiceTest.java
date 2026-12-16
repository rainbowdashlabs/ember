/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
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
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Categories, the financial year and budgets, and who reads which budget. */
class FinancePlanningServiceTest extends RepositoryTestBase {
    private static final FinanceAccountRepository financeAccounts = new FinanceAccountRepository();
    private static final FinanceCategoryRepository categoryRepo = new FinanceCategoryRepository();
    private static FinanceCategoryService categories;
    private static FinanceBudgetService budgets;
    private static FinanceSetupService setup;

    private static Station station;
    private static Station otherStation;
    private static Account readerAccount;
    private static Account outsiderAccount;
    private static StationMember reader;
    private static StationMember outsider;
    private static StationMember foreignMember;

    @BeforeAll
    static void setup() {
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                new FinanceBookingRepository(),
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        var access = new FinanceAccessService(
                financeAccounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        budgets = new FinanceBudgetService(
                new FinanceBudgetRepository(),
                categoryRepo,
                financeAccounts,
                new FinanceBookingRepository(),
                access,
                restrictionService,
                stationRepo,
                financeChanges());
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                financeAccounts,
                new FinanceBookingRepository(),
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        station = stationRepo.create("Finance Planning Service Station");
        otherStation = stationRepo.create("Finance Planning Other Station");
        readerAccount = accountRepo.create("planning-reader@test.com", "Rita", "Reader");
        outsiderAccount = accountRepo.create("planning-outsider@test.com", "Olaf", "Outsider");
        reader = stationMemberRepo.create(station.id(), readerAccount.id());
        outsider = stationMemberRepo.create(station.id(), outsiderAccount.id());
        foreignMember = stationMemberRepo.create(otherStation.id(), outsiderAccount.id());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
        accountRepo.delete(readerAccount.id());
        accountRepo.delete(outsiderAccount.id());
    }

    /** The year start is a month, and the current year follows it. */
    @Test
    void theYearStartsInAMonth() {
        assertRefused(FinanceRefusal.YEAR_START_MONTH_INVALID, () -> categories.saveSettings(station.id(), 13, null));
        assertRefused(FinanceRefusal.YEAR_START_MONTH_INVALID, () -> categories.saveSettings(station.id(), 0, null));

        var settings = categories.saveSettings(station.id(), 1, null);
        assertEquals(BudgetVisibility.ACCOUNT_READERS, settings.budgetVisibility());

        assertEquals(settings, categories.settings(station.id()));
        int current =
                categories.currentYear(station.id(), FinanceSettings.DEFAULTS).year();
        assertTrue(Math.abs(LocalDate.now().getYear() - current) <= 1);
    }

    /** Names are trimmed and unique, categories go one level deep, and a parent with children stays. */
    @Test
    void categoriesGoOneLevelDeep() {
        var gear = categories.create(station.id(), new CategoryDraft(null, " Gear ", CategoryDirection.EXPENSE));
        var boots = categories.create(station.id(), new CategoryDraft(gear.id(), "Boots", CategoryDirection.EXPENSE));
        var foreign =
                categories.create(otherStation.id(), new CategoryDraft(null, "Foreign", CategoryDirection.EXPENSE));
        var other = categories.create(station.id(), new CategoryDraft(null, "Other", CategoryDirection.BOTH));

        assertEquals("Gear", gear.name());
        assertRefused(
                FinanceRefusal.CATEGORY_NAME_MISSING,
                () -> categories.create(station.id(), new CategoryDraft(null, " ", CategoryDirection.INCOME)));
        assertRefused(
                FinanceRefusal.CATEGORY_NAME_TAKEN,
                () -> categories.create(station.id(), new CategoryDraft(null, "gear", CategoryDirection.INCOME)));
        assertRefused(
                FinanceRefusal.CATEGORY_TOO_DEEP,
                () -> categories.create(
                        station.id(), new CategoryDraft(boots.id(), "Laces", CategoryDirection.EXPENSE)));
        assertRefused(
                FinanceRefusal.CATEGORY_PARENT_NOT_HERE,
                () -> categories.create(
                        station.id(), new CategoryDraft(foreign.id(), "Mine", CategoryDirection.EXPENSE)));
        assertRefused(
                FinanceRefusal.CATEGORY_TOO_DEEP,
                () -> categories.update(
                        gear, new CategoryDraft(other.id(), "Gear", CategoryDirection.EXPENSE), SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.CATEGORY_TOO_DEEP,
                () -> categories.update(
                        other, new CategoryDraft(other.id(), "Other", CategoryDirection.EXPENSE), SYSTEM_ACTOR));
        assertRefused(FinanceRefusal.CATEGORY_HAS_CHILDREN, () -> categories.delete(gear));

        var moved = categories.update(
                other, new CategoryDraft(gear.id(), "Other gear", CategoryDirection.EXPENSE), SYSTEM_ACTOR);
        assertEquals(gear.id(), moved.parentId());
        assertTrue(categories.setArchived(boots.id(), true).archived());
        assertEquals(
                boots.id(), categories.findCategory(boots.id()).orElseThrow().id());
        assertTrue(categories.categories(station.id()).stream().anyMatch(c -> c.id() == moved.id()));
        categories.delete(boots);
        categories.delete(moved);
        categories.delete(gear);
        assertRefused(FinanceRefusal.CATEGORY_NOT_HERE, () -> categories.setArchived(gear.id(), true));
    }

    /** A body that names no category name or direction is refused rather than failing. */
    @Test
    void missingNameOrDirectionIsRefused() {
        assertRefused(
                FinanceRefusal.CATEGORY_NAME_MISSING,
                () -> categories.create(station.id(), new CategoryDraft(null, null, CategoryDirection.INCOME)));
        assertRefused(
                FinanceRefusal.CATEGORY_DIRECTION_MISSING,
                () -> categories.create(station.id(), new CategoryDraft(null, "Ohne Richtung", null)));
    }

    /**
     * Finance managers read every budget; a reader of an account reads the station's budgets and that
     * account's; somebody reading no account reads none. A plan opened to the members shows every budget and
     * its use to those allowed to read it, and to nobody else: an owner without the permission sees their budget
     * but not its use.
     */
    @Test
    void budgetsAreReadAsFarAsAccountsAre() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Budgeted", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var readable =
                setup.createAccount(station.id(), cash(holder.id(), "Readable"), nobody(), only(reader), SYSTEM_ACTOR);
        var hidden = setup.createAccount(station.id(), cash(holder.id(), "Hidden"), nobody(), nobody(), SYSTEM_ACTOR);

        var frame = budgets.create(financeActor(manager()), yearly(category.id(), null, null, 1000));
        var readablePart = budgets.create(
                financeActor(manager()),
                yearly(category.id(), readable.account().id(), frame.id(), 200));
        var hiddenPart = budgets.create(
                financeActor(manager()), yearly(category.id(), hidden.account().id(), frame.id(), 300));

        assertTrue(ids(budgets.budgets(financeActor(stationSession(outsider, StationPermission.FINANCE_MANAGER)), null))
                .containsAll(List.of(frame.id(), readablePart.id(), hiddenPart.id())));
        var readerSees = ids(budgets.budgets(financeActor(stationSession(reader)), null));
        assertTrue(readerSees.containsAll(List.of(frame.id(), readablePart.id())));
        assertFalse(readerSees.contains(hiddenPart.id()));
        var bystanderAccount = accountRepo.create("planning-bystander@test.com", "Ben", "Bystander");
        var bystander = stationMemberRepo.create(station.id(), bystanderAccount.id());
        assertTrue(
                budgets.budgets(financeActor(stationSession(bystander)), null).isEmpty());

        categories.saveSettings(station.id(), 1, BudgetVisibility.MEMBERS);
        assertTrue(
                budgets.budgets(financeActor(stationSession(bystander)), null).isEmpty());
        assertTrue(ids(budgets.budgets(
                        financeActor(stationSession(bystander, StationPermission.FINANCE_BUDGET_READ)), null))
                .contains(hiddenPart.id()));
        var readerWithoutPlan = ids(budgets.budgets(financeActor(stationSession(reader)), null));
        assertFalse(readerWithoutPlan.contains(hiddenPart.id()));
        assertNotNull(viewOf(
                        budgets.budgets(
                                financeActor(stationSession(bystander, StationPermission.FINANCE_BUDGET_READ)), null),
                        hiddenPart.id())
                .spending()
                .usedCents());
        var ownerAccount = accountRepo.create("planning-owner@test.com", "Olga", "Owner");
        var owner = stationMemberRepo.create(station.id(), ownerAccount.id());
        var ownedPart = budgets.create(
                financeActor(manager()),
                new BudgetDraft(
                        category.id(), hidden.account().id(), hiddenPart.id(), null, 2026, 100, 0, only(owner)));
        assertNull(viewOf(budgets.budgets(financeActor(stationSession(owner)), null), ownedPart.id())
                .spending()
                .usedCents());
        categories.saveSettings(station.id(), 1, BudgetVisibility.ACCOUNT_READERS);
        budgets.delete(financeActor(manager()), frame);
    }

    /**
     * Money on a category and an account counts against the most specific budget of its day's year, which an invoice
     * names next to its category; where the caller may not read that budget, the frame above it they read is named,
     * and another year has none.
     */
    @Test
    void theBudgetSomeMoneyCountsAgainstIsNamedToItsReaders() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Matched", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var readable = setup.createAccount(
                station.id(), cash(holder.id(), "Match Readable"), nobody(), only(reader), SYSTEM_ACTOR);
        var hidden =
                setup.createAccount(station.id(), cash(holder.id(), "Match Hidden"), nobody(), nobody(), SYSTEM_ACTOR);
        var frame = budgets.create(financeActor(manager()), yearly(category.id(), null, null, 1000));
        var part = budgets.create(
                financeActor(manager()),
                yearly(category.id(), readable.account().id(), frame.id(), 200));
        var hiddenPart = budgets.create(
                financeActor(manager()), yearly(category.id(), hidden.account().id(), frame.id(), 300));
        var day = LocalDate.of(2026, 6, 1);
        try {
            var match = budgets.budgetFor(
                            stationSession(reader), readable.account().id(), null, category.id(), day)
                    .orElseThrow();
            assertEquals(part.id(), match.budgetId());
            assertEquals("Matched", match.categoryName());
            assertEquals(2026, match.year());
            assertEquals(
                    hiddenPart.id(),
                    budgets.budgetFor(manager(), hidden.account().id(), null, category.id(), day)
                            .orElseThrow()
                            .budgetId());
            assertEquals(
                    frame.id(),
                    budgets.budgetFor(stationSession(reader), hidden.account().id(), null, category.id(), day)
                            .orElseThrow()
                            .budgetId());
            assertTrue(
                    budgets.budgetFor(manager(), readable.account().id(), null, category.id(), LocalDate.of(2031, 6, 1))
                            .isEmpty());
        } finally {
            budgets.delete(financeActor(manager()), frame);
        }
    }

    /**
     * Money on a fund counts against the budget kept for that fund, and money naming no fund against the budget of the
     * account's first fund; a fund of another account is refused.
     */
    @Test
    void theBudgetMatchFollowsTheFund() {
        var category =
                categories.create(station.id(), new CategoryDraft(null, "Fondstreffer", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Match holder", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var account = setup.createAccount(
                        station.id(), cash(holder.id(), "Match fund account"), nobody(), nobody(), SYSTEM_ACTOR)
                .account();
        var other = setup.createAccount(
                        station.id(), cash(holder.id(), "Match fund other"), nobody(), nobody(), SYSTEM_ACTOR)
                .account();
        var funds = new FinanceFundRepository();
        var first = funds.findByAccount(account.id()).getFirst();
        var youthFund = funds.create(account.id(), holder.id(), "Jugend", 0);
        var ours = budgets.create(financeActor(manager()), inFund(category.id(), account.id(), null, 2027, first.id()));
        var theirs = budgets.create(
                financeActor(manager()), inFund(category.id(), account.id(), null, 2027, youthFund.id()));
        var day = LocalDate.of(2027, 6, 1);

        assertEquals(
                ours.id(),
                budgets.budgetFor(manager(), account.id(), null, category.id(), day)
                        .orElseThrow()
                        .budgetId());
        assertEquals(
                ours.id(),
                budgets.budgetFor(manager(), account.id(), first.id(), category.id(), day)
                        .orElseThrow()
                        .budgetId());
        assertEquals(
                theirs.id(),
                budgets.budgetFor(manager(), account.id(), youthFund.id(), category.id(), day)
                        .orElseThrow()
                        .budgetId());
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> budgets.budgetFor(manager(), other.id(), youthFund.id(), category.id(), day));
    }

    /**
     * A budget shows per side what its parts set aside and what is free: spending from spending, income from income.
     * An owner splits within what each side holds.
     */
    @Test
    void partsSetTheirAmountsAsideOnEachSide() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Reserved", CategoryDirection.BOTH));
        var frame = budgets.create(
                financeActor(manager()),
                new BudgetDraft(category.id(), null, null, null, 2026, 1000, 600, only(reader)));
        budgets.create(
                financeActor(manager()),
                new BudgetDraft(category.id(), null, frame.id(), "Zeltlager", null, 300, 200, null));
        budgets.create(
                financeActor(manager()), new BudgetDraft(category.id(), null, frame.id(), "Kurs", null, 100, 0, null));

        var frameView = viewOf(budgets.budgets(financeActor(manager()), null), frame.id());

        assertEquals(new BudgetSide(1000, 400, 600, null, null), withoutUse(frameView.spending()));
        assertEquals(new BudgetSide(600, 200, 400, null, null), withoutUse(frameView.income()));
        assertEquals(2026, frameView.year().year());
        assertEquals(LocalDate.of(2026, 1, 1), frameView.year().start());
        assertRefused(
                FinanceRefusal.BUDGET_PARTS_EXCEED,
                () -> budgets.create(
                        financeActor(stationSession(reader)),
                        new BudgetDraft(category.id(), null, frame.id(), null, null, 0, 500, null)));
        budgets.delete(financeActor(manager()), frame);
    }

    /** A part stays within its frame: same category or one below it, and the frame's account if it has one. */
    @Test
    void aPartStaysWithinItsFrame() {
        var parent = categories.create(station.id(), new CategoryDraft(null, "Frame cat", CategoryDirection.EXPENSE));
        var child =
                categories.create(station.id(), new CategoryDraft(parent.id(), "Child cat", CategoryDirection.EXPENSE));
        var other = categories.create(station.id(), new CategoryDraft(null, "Other cat", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Frame holder", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var account =
                setup.createAccount(station.id(), cash(holder.id(), "Frame account"), nobody(), nobody(), SYSTEM_ACTOR);
        var otherAccount =
                setup.createAccount(station.id(), cash(holder.id(), "Other account"), nobody(), nobody(), SYSTEM_ACTOR);
        var foreignHolder = setup.createHolder(
                otherStation.id(),
                new HolderDraft("Fremd", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var foreignAccount = setup.createAccount(
                otherStation.id(), cash(foreignHolder.id(), "Fremd"), nobody(), nobody(), SYSTEM_ACTOR);
        var frame = budgets.create(
                financeActor(manager()), yearly(parent.id(), account.account().id(), null, 1000));
        var foreignCategory = categories.create(
                otherStation.id(), new CategoryDraft(null, "Foreign frame", CategoryDirection.EXPENSE));
        var foreignFrame = budgets.create(financeActor(foreignManager()), yearly(foreignCategory.id(), null, null, 10));

        var part = budgets.create(
                financeActor(manager()), yearly(child.id(), account.account().id(), frame.id(), 100));

        assertEquals(frame.id(), part.parentId());
        assertRefused(
                FinanceRefusal.BUDGET_PART_OUTSIDE_FRAME,
                () -> budgets.create(
                        financeActor(manager()),
                        yearly(other.id(), account.account().id(), frame.id(), 1)));
        assertRefused(
                FinanceRefusal.BUDGET_PART_OUTSIDE_FRAME,
                () -> budgets.create(
                        financeActor(manager()),
                        yearly(child.id(), otherAccount.account().id(), frame.id(), 1)));
        assertRefused(
                FinanceRefusal.BUDGET_PART_OUTSIDE_FRAME,
                () -> budgets.create(financeActor(manager()), yearly(child.id(), null, frame.id(), 1)));
        assertRefused(
                FinanceRefusal.BUDGET_PARENT_NOT_HERE,
                () -> budgets.create(financeActor(manager()), yearly(parent.id(), null, foreignFrame.id(), 1)));
        assertRefused(
                FinanceRefusal.BUDGET_ACCOUNT_NOT_HERE,
                () -> budgets.create(
                        financeActor(manager()),
                        yearly(parent.id(), foreignAccount.account().id(), null, 1)));
        assertRefused(
                FinanceRefusal.CATEGORY_NOT_HERE,
                () -> budgets.create(financeActor(manager()), yearly(foreignCategory.id(), null, null, 1)));
        assertRefused(
                FinanceRefusal.BUDGET_HAS_PARTS,
                () -> budgets.update(
                        financeActor(manager()),
                        frame,
                        yearly(other.id(), account.account().id(), null, 1000)));

        var raised = budgets.update(
                financeActor(manager()),
                frame,
                yearly(parent.id(), account.account().id(), null, 2000));
        assertEquals(2000, raised.spendingCents());
        assertEquals(frame, budgets.findBudget(frame.id()).map(b -> frame).orElseThrow());
        budgets.delete(financeActor(manager()), frame);
        assertTrue(budgets.findBudget(part.id()).isEmpty());
    }

    /**
     * A budget needs its year and plans spending, income or both, never below zero, and only on the side its
     * category takes money.
     */
    @Test
    void aBudgetNeedsAYearAndFittingAmounts() {
        var spending = categories.create(station.id(), new CategoryDraft(null, "Spending", CategoryDirection.EXPENSE));
        var income = categories.create(station.id(), new CategoryDraft(null, "Income", CategoryDirection.INCOME));

        assertRefused(
                FinanceRefusal.BUDGET_YEAR_INVALID,
                () -> budgets.create(
                        financeActor(manager()), new BudgetDraft(spending.id(), null, null, null, null, 1, 0, null)));
        assertRefused(
                FinanceRefusal.BUDGET_AMOUNT_EMPTY,
                () -> budgets.create(
                        financeActor(manager()), new BudgetDraft(spending.id(), null, null, null, 2026, 0, 0, null)));
        assertRefused(
                FinanceRefusal.BUDGET_AMOUNT_NEGATIVE,
                () -> budgets.create(
                        financeActor(manager()), new BudgetDraft(spending.id(), null, null, null, 2026, -1, 5, null)));
        assertRefused(
                FinanceRefusal.BUDGET_SIDE_NOT_FOR_CATEGORY,
                () -> budgets.create(
                        financeActor(manager()), new BudgetDraft(spending.id(), null, null, null, 2026, 0, 5, null)));
        assertRefused(
                FinanceRefusal.BUDGET_SIDE_NOT_FOR_CATEGORY,
                () -> budgets.create(
                        financeActor(manager()), new BudgetDraft(income.id(), null, null, null, 2026, 5, 0, null)));
        assertRefused(
                FinanceRefusal.BUDGET_YEAR_INVALID,
                () -> budgets.create(
                        financeActor(manager()), new BudgetDraft(spending.id(), null, null, null, 1999, 1, 0, null)));
        assertRefused(
                FinanceRefusal.BUDGET_YEAR_INVALID,
                () -> budgets.create(
                        financeActor(manager()),
                        new BudgetDraft(spending.id(), null, null, null, 1_000_000, 1, 0, null)));
        var dues = budgets.create(
                financeActor(manager()), new BudgetDraft(income.id(), null, null, null, 2026, 0, 5, null));
        assertEquals(5, dues.incomeCents());
        budgets.delete(financeActor(manager()), dues);
    }

    /**
     * A budget on an archived category is still taken, new or changed, while its sides keep to the category's
     * direction.
     */
    @Test
    void aBudgetOnAnArchivedCategoryIsTaken() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Retired", CategoryDirection.EXPENSE));
        categories.setArchived(category.id(), true);

        var budget = budgets.create(
                financeActor(manager()), new BudgetDraft(category.id(), null, null, null, 2026, 40, 0, null));
        var raised = budgets.update(
                financeActor(manager()), budget, new BudgetDraft(category.id(), null, null, null, 2026, 60, 0, null));

        assertEquals(60, raised.spendingCents());
        assertRefused(
                FinanceRefusal.BUDGET_SIDE_NOT_FOR_CATEGORY,
                () -> budgets.update(
                        financeActor(manager()),
                        raised,
                        new BudgetDraft(category.id(), null, null, null, 2026, 60, 5, null)));
        budgets.delete(financeActor(manager()), raised);
    }

    /** A part belongs to its budget's year, whatever is entered, and a budget with parts keeps its year. */
    @Test
    void aPartBelongsToItsBudgetsYear() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Year", CategoryDirection.EXPENSE));
        var frame = budgets.create(financeActor(manager()), yearly(category.id(), null, null, 1000));

        var part = budgets.create(
                financeActor(manager()), new BudgetDraft(category.id(), null, frame.id(), null, 2031, 100, 0, null));

        assertEquals(2026, part.year());
        assertRefused(
                FinanceRefusal.BUDGET_HAS_PARTS,
                () -> budgets.update(
                        financeActor(manager()),
                        frame,
                        new BudgetDraft(category.id(), null, null, null, 2027, 1000, 0, null)));
        budgets.delete(financeActor(manager()), frame);
    }

    /**
     * A year's plan starts as a copy of the previous year's, with parts, amounts on both sides and owners, only
     * into a year without budgets and only by whoever sets up the finances; a budget on an archived category stays
     * behind.
     */
    @Test
    void aYearStartsAsACopyOfTheOneBefore() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Copied", CategoryDirection.BOTH));
        var frame = budgets.create(
                financeActor(manager()),
                new BudgetDraft(category.id(), null, null, "Lager", 2033, 1200, 800, only(reader)));
        budgets.create(
                financeActor(manager()),
                new BudgetDraft(category.id(), null, frame.id(), "Zelt", null, 300, 200, only(outsider)));
        var archived = categories.create(station.id(), new CategoryDraft(null, "Archived", CategoryDirection.EXPENSE));
        var left = budgets.create(
                financeActor(manager()), new BudgetDraft(archived.id(), null, null, null, 2033, 50, 0, null));
        categories.setArchived(archived.id(), true);

        assertRefused(FinanceRefusal.BUDGET_NOT_YOURS, () -> budgets.copyPreviousYear(stationSession(reader), 2034));
        var copied = budgets.copyPreviousYear(manager(), 2034);

        assertEquals(2, copied.size());
        var copiedFrame = copied.getFirst();
        assertEquals(2034, copiedFrame.year());
        assertEquals("Lager", copiedFrame.name());
        assertEquals(800, copiedFrame.incomeCents());
        var copiedPart = copied.get(1);
        assertEquals(copiedFrame.id(), copiedPart.parentId());
        assertEquals(2034, copiedPart.year());
        assertEquals(300, copiedPart.spendingCents());
        assertEquals(200, copiedPart.incomeCents());
        assertEquals(
                List.of(outsider.id()),
                viewOf(budgets.budgets(financeActor(manager()), 2034), copiedPart.id())
                        .owners()
                        .memberIds());
        assertEquals(
                List.of(reader.id()),
                viewOf(budgets.budgets(financeActor(manager()), null), copiedFrame.id())
                        .owners()
                        .memberIds());
        assertRefused(FinanceRefusal.BUDGET_YEAR_NOT_EMPTY, () -> budgets.copyPreviousYear(manager(), 2034));
        assertTrue(budgets.copyPreviousYear(manager(), 2036).isEmpty());
        assertRefused(FinanceRefusal.BUDGET_YEAR_INVALID, () -> budgets.copyPreviousYear(manager(), 1999));
        budgets.delete(financeActor(manager()), frame);
        budgets.delete(financeActor(manager()), copiedFrame);
        budgets.delete(financeActor(manager()), left);
    }

    /**
     * An owner of a budget splits it within what it holds, changes and removes its parts, sees them without
     * reading any account, and never changes the budget they own.
     */
    @Test
    void anOwnerLooksAfterWhatIsBelowTheirBudget() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Jugend", CategoryDirection.EXPENSE));
        var ownerSession = stationSession(outsider);
        var frame = budgets.create(
                financeActor(manager()),
                new BudgetDraft(category.id(), null, null, null, 2026, 1000, 0, only(outsider)));

        var part = budgets.create(financeActor(ownerSession), yearly(category.id(), null, frame.id(), 600));
        var grandchild = budgets.create(financeActor(ownerSession), yearly(category.id(), null, part.id(), 100));
        assertRefused(
                FinanceRefusal.BUDGET_PARTS_EXCEED,
                () -> budgets.create(financeActor(ownerSession), yearly(category.id(), null, frame.id(), 500)));
        var shifted = budgets.update(financeActor(ownerSession), part, yearly(category.id(), null, null, 900));
        assertEquals(900, shifted.spendingCents());
        assertRefused(
                FinanceRefusal.BUDGET_PARTS_EXCEED,
                () -> budgets.update(financeActor(ownerSession), part, yearly(category.id(), null, null, 1100)));
        assertRefused(
                FinanceRefusal.BUDGET_NOT_YOURS,
                () -> budgets.update(financeActor(ownerSession), frame, yearly(category.id(), null, null, 5000)));
        assertRefused(FinanceRefusal.BUDGET_NOT_YOURS, () -> budgets.delete(financeActor(ownerSession), frame));
        assertRefused(
                FinanceRefusal.BUDGET_NOT_YOURS,
                () -> budgets.create(financeActor(ownerSession), yearly(category.id(), null, null, 1)));
        assertRefused(
                FinanceRefusal.BUDGET_PARENT_NOT_HERE,
                () -> budgets.create(financeActor(stationSession(reader)), yearly(category.id(), null, frame.id(), 1)));

        var seen = budgets.budgets(financeActor(ownerSession), null);
        var frameView = seen.stream()
                .filter(view -> view.budget().id() == frame.id())
                .findFirst()
                .orElseThrow();
        var partView = seen.stream()
                .filter(view -> view.budget().id() == part.id())
                .findFirst()
                .orElseThrow();
        assertEquals(List.of(outsider.id()), frameView.owners().memberIds());
        assertFalse(frameView.mayChange());
        assertTrue(frameView.maySplit());
        assertTrue(partView.mayChange());
        assertTrue(ids(seen).contains(grandchild.id()));

        budgets.delete(financeActor(ownerSession), part);
        assertTrue(budgets.findBudget(grandchild.id()).isEmpty());
        assertRefused(
                FinanceRefusal.BUDGET_OWNERS_ELSEWHERE,
                () -> budgets.create(
                        financeActor(manager()),
                        new BudgetDraft(category.id(), null, null, null, 2026, 1, 0, only(stranger()))));
        budgets.delete(financeActor(manager()), frame);
    }

    /** An owner cannot shrink a part below what its own parts set aside. */
    @Test
    void anOwnerCannotShrinkAPartBelowItsParts() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Shrinking", CategoryDirection.EXPENSE));
        var owner = stationSession(outsider);
        var frame = budgets.create(
                financeActor(manager()),
                new BudgetDraft(category.id(), null, null, null, 2026, 1000, 0, only(outsider)));
        var part = budgets.create(financeActor(owner), yearly(category.id(), null, frame.id(), 900));
        budgets.create(financeActor(owner), yearly(category.id(), null, part.id(), 800));

        assertRefused(
                FinanceRefusal.BUDGET_PARTS_EXCEED,
                () -> budgets.update(financeActor(owner), part, yearly(category.id(), null, null, 100)));
        assertEquals(
                850,
                budgets.update(financeActor(owner), part, yearly(category.id(), null, null, 850))
                        .spendingCents());
        budgets.delete(financeActor(manager()), frame);
    }

    /** An owner puts parts only on accounts they read, and a budget they cannot see answers as not being there. */
    @Test
    void anOwnerKeepsToWhatTheyRead() {
        var category =
                categories.create(station.id(), new CategoryDraft(null, "Owner accounts", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Owner holder", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var closed = setup.createAccount(
                station.id(), cash(holder.id(), "Closed to owner"), nobody(), nobody(), SYSTEM_ACTOR);
        var readable = setup.createAccount(
                station.id(), cash(holder.id(), "Read by owner"), nobody(), only(outsider), SYSTEM_ACTOR);
        var owner = stationSession(outsider);
        var frame = budgets.create(
                financeActor(manager()),
                new BudgetDraft(category.id(), null, null, null, 2026, 1000, 0, only(outsider)));
        var hidden = budgets.create(
                financeActor(manager()), yearly(category.id(), closed.account().id(), null, 50));

        assertRefused(
                FinanceRefusal.BUDGET_ACCOUNT_NOT_YOURS,
                () -> budgets.create(
                        financeActor(owner),
                        yearly(category.id(), closed.account().id(), frame.id(), 10)));
        assertEquals(
                readable.account().id(),
                budgets.create(
                                financeActor(owner),
                                yearly(category.id(), readable.account().id(), frame.id(), 10))
                        .accountId());
        var closedFrame = budgets.create(
                financeActor(manager()),
                new BudgetDraft(category.id(), closed.account().id(), null, null, 2026, 500, 0, only(outsider)));
        var inherited = budgets.create(
                financeActor(owner), yearly(category.id(), closed.account().id(), closedFrame.id(), 100));
        assertEquals(
                200,
                budgets.update(
                                financeActor(owner),
                                inherited,
                                yearly(category.id(), closed.account().id(), null, 200))
                        .spendingCents());
        budgets.delete(financeActor(manager()), closedFrame);
        assertRefused(FinanceRefusal.BUDGET_NOT_HERE, () -> budgets.delete(financeActor(owner), hidden));
        assertRefused(
                FinanceRefusal.BUDGET_PARENT_NOT_HERE,
                () -> budgets.create(financeActor(owner), yearly(category.id(), null, hidden.id(), 1)));
        assertRefused(FinanceRefusal.BUDGET_NOT_YOURS, () -> budgets.delete(financeActor(owner), frame));
        budgets.delete(financeActor(manager()), frame);
        budgets.delete(financeActor(manager()), hidden);
    }

    /** A category stays below its parent while parts of a budget kept for the parent use it. */
    @Test
    void aCategoryWithPartsBelowAFrameStaysPut() {
        var parent = categories.create(station.id(), new CategoryDraft(null, "Equipment", CategoryDirection.EXPENSE));
        var boots = categories.create(station.id(), new CategoryDraft(parent.id(), "Boots", CategoryDirection.EXPENSE));
        var frame = budgets.create(financeActor(manager()), yearly(parent.id(), null, null, 1000));
        budgets.create(financeActor(manager()), yearly(boots.id(), null, frame.id(), 100));

        assertRefused(
                FinanceRefusal.CATEGORY_USED_BY_PARTS,
                () -> categories.update(
                        boots, new CategoryDraft(null, "Boots", CategoryDirection.EXPENSE), SYSTEM_ACTOR));
        assertEquals(
                "Safety boots",
                categories
                        .update(
                                boots,
                                new CategoryDraft(parent.id(), "Safety boots", CategoryDirection.EXPENSE),
                                SYSTEM_ACTOR)
                        .name());
        budgets.delete(financeActor(manager()), frame);
    }

    /** A category keeps every side its budgets plan: it does not stop taking money in while a budget expects some. */
    @Test
    void aCategoryKeepsTheSidesItsBudgetsPlan() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Both ways", CategoryDirection.BOTH));
        var budget = budgets.create(
                financeActor(manager()), new BudgetDraft(category.id(), null, null, null, 2026, 100, 50, null));

        assertRefused(
                FinanceRefusal.CATEGORY_SIDE_USED_BY_BUDGETS,
                () -> categories.update(
                        category, new CategoryDraft(null, "Both ways", CategoryDirection.EXPENSE), SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.CATEGORY_SIDE_USED_BY_BUDGETS,
                () -> categories.update(
                        category, new CategoryDraft(null, "Both ways", CategoryDirection.INCOME), SYSTEM_ACTOR));
        budgets.update(
                financeActor(manager()), budget, new BudgetDraft(category.id(), null, null, null, 2026, 100, 0, null));
        assertEquals(
                CategoryDirection.EXPENSE,
                categories
                        .update(category, new CategoryDraft(null, "Both ways", CategoryDirection.EXPENSE), SYSTEM_ACTOR)
                        .direction());
        budgets.delete(financeActor(manager()), budget);
    }

    private static StationSession manager() {
        return stationSession(outsider, StationPermission.FINANCE_MANAGER);
    }

    private static StationSession foreignManager() {
        return stationSession(foreignMember, StationPermission.FINANCE_MANAGER);
    }

    /**
     * A budget of a fund needs an account and a fund of it, not an archived one; a part takes its frame's fund and may
     * not leave it; a frame with parts keeps its fund; a copy to the next year keeps the fund.
     */
    @Test
    void aBudgetIsKeptForAFundOfItsAccount() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Fonds", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Fund holder", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var account = setup.createAccount(
                        station.id(), cash(holder.id(), "Fund account"), nobody(), nobody(), SYSTEM_ACTOR)
                .account();
        var other = setup.createAccount(station.id(), cash(holder.id(), "Fund other"), nobody(), nobody(), SYSTEM_ACTOR)
                .account();
        var funds = new FinanceFundRepository();
        var first = funds.findByAccount(account.id()).getFirst();
        var youthFund = funds.create(account.id(), holder.id(), "Jugend", 0);
        var spare = funds.create(account.id(), holder.id(), "Rücklage", 0);
        funds.setArchived(spare.id(), true);

        var frame = budgets.create(
                financeActor(manager()), inFund(category.id(), account.id(), null, 2029, youthFund.id()));
        var part = budgets.create(financeActor(manager()), inFund(category.id(), account.id(), frame.id(), null, null));

        assertEquals(youthFund.id(), frame.fundId());
        assertEquals(youthFund.id(), part.fundId());
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> budgets.create(financeActor(manager()), inFund(category.id(), null, null, 2029, youthFund.id())));
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> budgets.create(
                        financeActor(manager()), inFund(category.id(), other.id(), null, 2029, youthFund.id())));
        assertRefused(
                FinanceRefusal.FUND_ARCHIVED,
                () -> budgets.create(
                        financeActor(manager()), inFund(category.id(), account.id(), null, 2029, spare.id())));
        assertRefused(
                FinanceRefusal.BUDGET_PART_OUTSIDE_FRAME,
                () -> budgets.create(
                        financeActor(manager()), inFund(category.id(), account.id(), frame.id(), null, first.id())));
        assertRefused(
                FinanceRefusal.BUDGET_HAS_PARTS,
                () -> budgets.update(
                        financeActor(manager()), frame, inFund(category.id(), account.id(), null, 2029, first.id())));
        var copied = budgets.copyPreviousYear(manager(), 2030).stream()
                .filter(budget -> budget.categoryId() == category.id())
                .toList();
        assertEquals(
                List.of(youthFund.id(), youthFund.id()),
                copied.stream().map(FinanceBudget::fundId).toList());
    }

    /**
     * Whoever reads one fund only sees the budgets kept for that fund, not those of another fund of the account, and
     * the use of a budget of the whole station only while every booking it counts lies on what they read.
     */
    @Test
    void aFundsReadersSeeItsBudgets() {
        var category =
                categories.create(station.id(), new CategoryDraft(null, "Fondsblick", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Fund reader holder", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var account = setup.createAccount(
                        station.id(), cash(holder.id(), "Fund reader account"), nobody(), nobody(), SYSTEM_ACTOR)
                .account();
        var funds = new FinanceFundRepository();
        var first = funds.findByAccount(account.id()).getFirst();
        var youthFund = funds.create(account.id(), holder.id(), "Jugend", 0);
        var fundReader = stationMemberRepo.create(
                station.id(),
                accountRepo.create("budget-fund@test.com", "Fred", "Fund").id());
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_VIEWERS, youthFund.id(), only(fundReader));
        var ours = budgets.create(
                financeActor(manager()), inFund(category.id(), account.id(), null, 2028, youthFund.id()));
        var theirs =
                budgets.create(financeActor(manager()), inFund(category.id(), account.id(), null, 2028, first.id()));
        var noFundNamed =
                budgets.create(financeActor(manager()), inFund(category.id(), account.id(), null, 2028, null));
        var stationWide = budgets.create(financeActor(manager()), inFund(category.id(), null, null, 2028, null));

        var views = budgets.budgets(financeActor(stationSession(fundReader)), 2028);
        var seen = ids(views);

        assertTrue(seen.contains(ours.id()));
        assertFalse(seen.contains(theirs.id()));
        assertFalse(seen.contains(noFundNamed.id()));
        assertTrue(seen.contains(stationWide.id()));
        assertEquals(0L, viewOf(views, stationWide.id()).spending().usedCents(), "nothing booked, nothing to hide");
        assertNotNull(viewOf(views, ours.id()).spending().usedCents());
        var elsewhere = setup.createAccount(
                        station.id(), cash(holder.id(), "Fund reader elsewhere"), nobody(), nobody(), SYSTEM_ACTOR)
                .account();
        bookOn(elsewhere.id(), null, category.id(), 2028, -200);
        var afterBooking = budgets.budgets(financeActor(stationSession(fundReader)), 2028);
        assertNull(
                viewOf(afterBooking, stationWide.id()).spending().usedCents(),
                "money booked on an account the reader does not read hides the use of the station's budget");
        assertNotNull(viewOf(afterBooking, ours.id()).spending().usedCents());
    }

    /**
     * The use of a budget of the whole station shows to a reader of one fund while everything it counts lies on that
     * fund, with the exact amount, and is withheld once a part below it counts money on an account they do not read.
     */
    @Test
    void theUseOfAStationsBudgetFollowsWhereItWasBooked() {
        var category =
                categories.create(station.id(), new CategoryDraft(null, "Stationsblick", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Use holder", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var account = setup.createAccount(
                        station.id(), cash(holder.id(), "Use account"), nobody(), nobody(), SYSTEM_ACTOR)
                .account();
        var elsewhere = setup.createAccount(
                        station.id(), cash(holder.id(), "Use elsewhere"), nobody(), nobody(), SYSTEM_ACTOR)
                .account();
        var youthFund = new FinanceFundRepository().create(account.id(), holder.id(), "Jugend Stand", 0);
        var reader = stationMemberRepo.create(
                station.id(),
                accountRepo.create("budget-use@test.com", "Ute", "Use").id());
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_VIEWERS, youthFund.id(), only(reader));
        var stationWide = budgets.create(financeActor(manager()), inFund(category.id(), null, null, 2031, null));
        bookOn(account.id(), youthFund.id(), category.id(), 2031, -350);

        var onFund = budgets.budgets(financeActor(stationSession(reader)), 2031);
        assertEquals(350L, viewOf(onFund, stationWide.id()).spending().usedCents());

        var part = budgets.create(
                financeActor(manager()), inFund(category.id(), elsewhere.id(), stationWide.id(), 2031, null));
        bookOn(elsewhere.id(), null, category.id(), 2031, -120);

        var withPart = budgets.budgets(financeActor(stationSession(reader)), 2031);
        assertNull(viewOf(withPart, stationWide.id()).spending().usedCents());
        assertNull(viewOf(withPart, stationWide.id()).spending().orderedCents(), "what is ordered is withheld alike");
        assertTrue(ids(withPart).stream().noneMatch(id -> id == part.id()));
    }

    private static void bookOn(int accountId, Integer fundId, int categoryId, int year, long cents) {
        var repo = new FinanceBookingRepository();
        repo.create(new FinanceBooking(
                0,
                station.id(),
                accountId,
                fundId,
                year,
                repo.nextNumber(accountId, year),
                LocalDate.of(year, 3, 1),
                cents,
                categoryId,
                null,
                null,
                "",
                "",
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH));
    }

    private static BudgetDraft inFund(
            int categoryId, Integer accountId, Integer parentId, Integer year, Integer fundId) {
        return new BudgetDraft(categoryId, accountId, parentId, null, year, 500, 0, null, fundId);
    }

    private static StationMember stranger() {
        return foreignMember;
    }

    private static BudgetDraft yearly(int categoryId, Integer accountId, Integer parentId, long amount) {
        return new BudgetDraft(categoryId, accountId, parentId, null, 2026, amount, 0, null);
    }

    private static BudgetView viewOf(List<BudgetView> views, int budgetId) {
        return views.stream()
                .filter(view -> view.budget().id() == budgetId)
                .findFirst()
                .orElseThrow();
    }

    private static BudgetSide withoutUse(BudgetSide side) {
        return new BudgetSide(side.plannedCents(), side.reservedCents(), side.freeCents(), null, null);
    }

    private static List<Integer> ids(List<BudgetView> views) {
        return views.stream().map(view -> view.budget().id()).toList();
    }

    private static AccountDraft cash(int holderId, String name) {
        return new AccountDraft(holderId, name, AccountKind.CASH, null, null, null, false);
    }

    private static RestrictionAudience nobody() {
        return RestrictionAudience.empty();
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }
}
