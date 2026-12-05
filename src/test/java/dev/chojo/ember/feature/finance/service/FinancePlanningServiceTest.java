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
import dev.chojo.ember.feature.finance.entity.BudgetInterval;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
                stationRepo);
        var access = new FinanceAccessService(financeAccounts, restrictionService);
        budgets = new FinanceBudgetService(
                new FinanceBudgetRepository(),
                categoryRepo,
                financeAccounts,
                new FinanceBookingRepository(),
                access,
                restrictionService,
                stationRepo);
        setup = new FinanceSetupService(
                new FinanceHolderRepository(), financeAccounts, new FinanceBookingRepository(), restrictionService);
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
                () -> categories.update(gear, new CategoryDraft(other.id(), "Gear", CategoryDirection.EXPENSE)));
        assertRefused(
                FinanceRefusal.CATEGORY_TOO_DEEP,
                () -> categories.update(other, new CategoryDraft(other.id(), "Other", CategoryDirection.EXPENSE)));
        assertRefused(FinanceRefusal.CATEGORY_HAS_CHILDREN, () -> categories.delete(gear));

        var moved = categories.update(other, new CategoryDraft(gear.id(), "Other gear", CategoryDirection.EXPENSE));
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
        var holder =
                setup.createHolder(station.id(), new HolderDraft("Verein", null, null, null, null, null, null, null));
        var readable = setup.createAccount(station.id(), cash(holder.id(), "Readable"), nobody(), only(reader));
        var hidden = setup.createAccount(station.id(), cash(holder.id(), "Hidden"), nobody(), nobody());

        var frame = budgets.create(manager(), yearly(category.id(), null, null, 1000));
        var readablePart = budgets.create(
                manager(), yearly(category.id(), readable.account().id(), frame.id(), 200));
        var hiddenPart =
                budgets.create(manager(), yearly(category.id(), hidden.account().id(), frame.id(), 300));

        assertTrue(ids(budgets.budgets(stationSession(outsider, StationPermission.FINANCE_MANAGER)))
                .containsAll(List.of(frame.id(), readablePart.id(), hiddenPart.id())));
        var readerSees = ids(budgets.budgets(stationSession(reader)));
        assertTrue(readerSees.containsAll(List.of(frame.id(), readablePart.id())));
        assertFalse(readerSees.contains(hiddenPart.id()));
        var bystanderAccount = accountRepo.create("planning-bystander@test.com", "Ben", "Bystander");
        var bystander = stationMemberRepo.create(station.id(), bystanderAccount.id());
        assertTrue(budgets.budgets(stationSession(bystander)).isEmpty());

        categories.saveSettings(station.id(), 1, BudgetVisibility.MEMBERS);
        assertTrue(budgets.budgets(stationSession(bystander)).isEmpty());
        assertTrue(ids(budgets.budgets(stationSession(bystander, StationPermission.FINANCE_BUDGET_READ)))
                .contains(hiddenPart.id()));
        var readerWithoutPlan = ids(budgets.budgets(stationSession(reader)));
        assertFalse(readerWithoutPlan.contains(hiddenPart.id()));
        assertNotNull(viewOf(
                        budgets.budgets(stationSession(bystander, StationPermission.FINANCE_BUDGET_READ)),
                        hiddenPart.id())
                .usedCents());
        var ownerAccount = accountRepo.create("planning-owner@test.com", "Olga", "Owner");
        var owner = stationMemberRepo.create(station.id(), ownerAccount.id());
        var ownedPart = budgets.create(
                manager(),
                new BudgetDraft(
                        category.id(),
                        hidden.account().id(),
                        hiddenPart.id(),
                        null,
                        100,
                        LocalDate.of(2026, 1, 1),
                        null,
                        BudgetInterval.YEARLY,
                        only(owner)));
        assertNull(
                viewOf(budgets.budgets(stationSession(owner)), ownedPart.id()).usedCents());
        categories.saveSettings(station.id(), 1, BudgetVisibility.ACCOUNT_READERS);
        budgets.delete(manager(), frame);
    }

    /** A running frame shows what its running parts set aside and what is free; an ended part frees its amount again. */
    @Test
    void runningPartsSetTheirAmountAside() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Reserved", CategoryDirection.EXPENSE));
        var today = LocalDate.now();
        var frame = budgets.create(
                manager(),
                new BudgetDraft(
                        category.id(),
                        null,
                        null,
                        null,
                        1000,
                        today.minusMonths(1),
                        null,
                        BudgetInterval.YEARLY,
                        null));
        budgets.create(
                manager(),
                new BudgetDraft(
                        category.id(),
                        null,
                        frame.id(),
                        "Zuschuss",
                        300,
                        today.minusDays(5),
                        today.plusDays(5),
                        null,
                        null));
        budgets.create(
                manager(),
                new BudgetDraft(
                        category.id(),
                        null,
                        frame.id(),
                        "Alt",
                        200,
                        today.minusMonths(2),
                        today.minusDays(40),
                        null,
                        null));
        var future = budgets.create(
                manager(),
                new BudgetDraft(
                        category.id(), null, null, null, 50, today.plusDays(10), today.plusDays(20), null, null));

        var views = budgets.budgets(stationSession(outsider, StationPermission.FINANCE_MANAGER));
        var frameView = views.stream()
                .filter(v -> v.budget().id() == frame.id())
                .findFirst()
                .orElseThrow();
        var futureView = views.stream()
                .filter(v -> v.budget().id() == future.id())
                .findFirst()
                .orElseThrow();

        assertEquals(300, frameView.reservedCents());
        assertEquals(700, frameView.freeCents());
        assertEquals(today.minusMonths(1), frameView.period().start());
        assertNull(futureView.period());
        assertEquals(0, futureView.freeCents());
        budgets.delete(manager(), frame);
        budgets.delete(manager(), future);
    }

    /** A part stays within its frame: same category or one below it, and the frame's account if it has one. */
    @Test
    void aPartStaysWithinItsFrame() {
        var parent = categories.create(station.id(), new CategoryDraft(null, "Frame cat", CategoryDirection.EXPENSE));
        var child =
                categories.create(station.id(), new CategoryDraft(parent.id(), "Child cat", CategoryDirection.EXPENSE));
        var other = categories.create(station.id(), new CategoryDraft(null, "Other cat", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(), new HolderDraft("Frame holder", null, null, null, null, null, null, null));
        var account = setup.createAccount(station.id(), cash(holder.id(), "Frame account"), nobody(), nobody());
        var otherAccount = setup.createAccount(station.id(), cash(holder.id(), "Other account"), nobody(), nobody());
        var foreignHolder = setup.createHolder(
                otherStation.id(), new HolderDraft("Fremd", null, null, null, null, null, null, null));
        var foreignAccount =
                setup.createAccount(otherStation.id(), cash(foreignHolder.id(), "Fremd"), nobody(), nobody());
        var frame =
                budgets.create(manager(), yearly(parent.id(), account.account().id(), null, 1000));
        var foreignCategory = categories.create(
                otherStation.id(), new CategoryDraft(null, "Foreign frame", CategoryDirection.EXPENSE));
        var foreignFrame = budgets.create(foreignManager(), yearly(foreignCategory.id(), null, null, 10));

        var part =
                budgets.create(manager(), yearly(child.id(), account.account().id(), frame.id(), 100));

        assertEquals(frame.id(), part.parentId());
        assertRefused(
                FinanceRefusal.BUDGET_PART_OUTSIDE_FRAME,
                () -> budgets.create(
                        manager(), yearly(other.id(), account.account().id(), frame.id(), 1)));
        assertRefused(
                FinanceRefusal.BUDGET_PART_OUTSIDE_FRAME,
                () -> budgets.create(
                        manager(), yearly(child.id(), otherAccount.account().id(), frame.id(), 1)));
        assertRefused(
                FinanceRefusal.BUDGET_PART_OUTSIDE_FRAME,
                () -> budgets.create(manager(), yearly(child.id(), null, frame.id(), 1)));
        assertRefused(
                FinanceRefusal.BUDGET_PARENT_NOT_HERE,
                () -> budgets.create(manager(), yearly(parent.id(), null, foreignFrame.id(), 1)));
        assertRefused(
                FinanceRefusal.BUDGET_ACCOUNT_NOT_HERE,
                () -> budgets.create(
                        manager(), yearly(parent.id(), foreignAccount.account().id(), null, 1)));
        assertRefused(
                FinanceRefusal.CATEGORY_NOT_HERE,
                () -> budgets.create(manager(), yearly(foreignCategory.id(), null, null, 1)));
        assertRefused(
                FinanceRefusal.BUDGET_HAS_PARTS,
                () -> budgets.update(
                        manager(), frame, yearly(other.id(), account.account().id(), null, 1000)));

        var raised = budgets.update(
                manager(), frame, yearly(parent.id(), account.account().id(), null, 2000));
        assertEquals(2000, raised.amountCents());
        assertEquals(frame, budgets.findBudget(frame.id()).map(b -> frame).orElseThrow());
        budgets.delete(manager(), frame);
        assertTrue(budgets.findBudget(part.id()).isEmpty());
    }

    /** A budget needs a start, a one-time budget a use-by date not before it, and no amount below zero. */
    @Test
    void aBudgetNeedsAValidPeriod() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Period", CategoryDirection.EXPENSE));
        var start = LocalDate.of(2026, 1, 1);

        assertRefused(
                FinanceRefusal.BUDGET_PERIOD_INVALID,
                () -> budgets.create(
                        manager(),
                        new BudgetDraft(category.id(), null, null, null, 1, null, null, BudgetInterval.MONTHLY, null)));
        assertRefused(
                FinanceRefusal.BUDGET_PERIOD_INVALID,
                () -> budgets.create(
                        manager(), new BudgetDraft(category.id(), null, null, null, 1, start, null, null, null)));
        assertRefused(
                FinanceRefusal.BUDGET_PERIOD_INVALID,
                () -> budgets.create(
                        manager(),
                        new BudgetDraft(category.id(), null, null, null, 1, start, start.minusDays(1), null, null)));
        assertRefused(
                FinanceRefusal.BUDGET_AMOUNT_NEGATIVE,
                () -> budgets.create(
                        manager(),
                        new BudgetDraft(
                                category.id(), null, null, null, -1, start, null, BudgetInterval.MONTHLY, null)));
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
                manager(),
                new BudgetDraft(
                        category.id(),
                        null,
                        null,
                        null,
                        1000,
                        LocalDate.of(2026, 1, 1),
                        null,
                        BudgetInterval.YEARLY,
                        only(outsider)));

        var part = budgets.create(ownerSession, yearly(category.id(), null, frame.id(), 600));
        var grandchild = budgets.create(ownerSession, yearly(category.id(), null, part.id(), 100));
        assertRefused(
                FinanceRefusal.BUDGET_PARTS_EXCEED,
                () -> budgets.create(ownerSession, yearly(category.id(), null, frame.id(), 500)));
        var shifted = budgets.update(ownerSession, part, yearly(category.id(), null, null, 900));
        assertEquals(900, shifted.amountCents());
        assertRefused(
                FinanceRefusal.BUDGET_PARTS_EXCEED,
                () -> budgets.update(ownerSession, part, yearly(category.id(), null, null, 1100)));
        assertRefused(
                FinanceRefusal.BUDGET_NOT_YOURS,
                () -> budgets.update(ownerSession, frame, yearly(category.id(), null, null, 5000)));
        assertRefused(FinanceRefusal.BUDGET_NOT_YOURS, () -> budgets.delete(ownerSession, frame));
        assertRefused(
                FinanceRefusal.BUDGET_NOT_YOURS,
                () -> budgets.create(ownerSession, yearly(category.id(), null, null, 1)));
        assertRefused(
                FinanceRefusal.BUDGET_PARENT_NOT_HERE,
                () -> budgets.create(stationSession(reader), yearly(category.id(), null, frame.id(), 1)));

        var seen = budgets.budgets(ownerSession);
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

        budgets.delete(ownerSession, part);
        assertTrue(budgets.findBudget(grandchild.id()).isEmpty());
        assertRefused(
                FinanceRefusal.BUDGET_OWNERS_ELSEWHERE,
                () -> budgets.create(
                        manager(),
                        new BudgetDraft(
                                category.id(),
                                null,
                                null,
                                null,
                                1,
                                LocalDate.of(2026, 1, 1),
                                null,
                                BudgetInterval.YEARLY,
                                only(stranger()))));
        budgets.delete(manager(), frame);
    }

    /** An owner's parts may not exceed the budget from the day the budget starts, even when they start earlier. */
    @Test
    void anOwnersPartsStayWithinFromTheBudgetsStart() {
        var category =
                categories.create(station.id(), new CategoryDraft(null, "Later frame", CategoryDirection.EXPENSE));
        var owner = stationSession(outsider);
        var frame = budgets.create(
                manager(),
                new BudgetDraft(
                        category.id(),
                        null,
                        null,
                        null,
                        1000,
                        LocalDate.of(2026, 3, 1),
                        null,
                        BudgetInterval.YEARLY,
                        only(outsider)));
        budgets.create(
                owner,
                new BudgetDraft(
                        category.id(),
                        null,
                        frame.id(),
                        null,
                        800,
                        LocalDate.of(2026, 1, 1),
                        null,
                        BudgetInterval.YEARLY,
                        null));

        assertRefused(
                FinanceRefusal.BUDGET_PARTS_EXCEED,
                () -> budgets.create(
                        owner,
                        new BudgetDraft(
                                category.id(),
                                null,
                                frame.id(),
                                null,
                                800,
                                LocalDate.of(2026, 1, 1),
                                null,
                                BudgetInterval.YEARLY,
                                null)));
        budgets.delete(manager(), frame);
    }

    /** An owner cannot shrink a part below what its own parts set aside. */
    @Test
    void anOwnerCannotShrinkAPartBelowItsParts() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Shrinking", CategoryDirection.EXPENSE));
        var owner = stationSession(outsider);
        var frame = budgets.create(
                manager(),
                new BudgetDraft(
                        category.id(),
                        null,
                        null,
                        null,
                        1000,
                        LocalDate.of(2026, 1, 1),
                        null,
                        BudgetInterval.YEARLY,
                        only(outsider)));
        var part = budgets.create(owner, yearly(category.id(), null, frame.id(), 900));
        budgets.create(owner, yearly(category.id(), null, part.id(), 800));

        assertRefused(
                FinanceRefusal.BUDGET_PARTS_EXCEED,
                () -> budgets.update(owner, part, yearly(category.id(), null, null, 100)));
        assertEquals(
                850,
                budgets.update(owner, part, yearly(category.id(), null, null, 850))
                        .amountCents());
        budgets.delete(manager(), frame);
    }

    /** An owner puts parts only on accounts they read, and a budget they cannot see answers as not being there. */
    @Test
    void anOwnerKeepsToWhatTheyRead() {
        var category =
                categories.create(station.id(), new CategoryDraft(null, "Owner accounts", CategoryDirection.EXPENSE));
        var holder = setup.createHolder(
                station.id(), new HolderDraft("Owner holder", null, null, null, null, null, null, null));
        var closed = setup.createAccount(station.id(), cash(holder.id(), "Closed to owner"), nobody(), nobody());
        var readable = setup.createAccount(station.id(), cash(holder.id(), "Read by owner"), nobody(), only(outsider));
        var owner = stationSession(outsider);
        var frame = budgets.create(
                manager(),
                new BudgetDraft(
                        category.id(),
                        null,
                        null,
                        null,
                        1000,
                        LocalDate.of(2026, 1, 1),
                        null,
                        BudgetInterval.YEARLY,
                        only(outsider)));
        var hidden =
                budgets.create(manager(), yearly(category.id(), closed.account().id(), null, 50));

        assertRefused(
                FinanceRefusal.BUDGET_ACCOUNT_NOT_YOURS,
                () -> budgets.create(
                        owner, yearly(category.id(), closed.account().id(), frame.id(), 10)));
        assertEquals(
                readable.account().id(),
                budgets.create(owner, yearly(category.id(), readable.account().id(), frame.id(), 10))
                        .accountId());
        var closedFrame = budgets.create(
                manager(),
                new BudgetDraft(
                        category.id(),
                        closed.account().id(),
                        null,
                        null,
                        500,
                        LocalDate.of(2026, 1, 1),
                        null,
                        BudgetInterval.YEARLY,
                        only(outsider)));
        var inherited =
                budgets.create(owner, yearly(category.id(), closed.account().id(), closedFrame.id(), 100));
        assertEquals(
                200,
                budgets.update(
                                owner,
                                inherited,
                                yearly(category.id(), closed.account().id(), null, 200))
                        .amountCents());
        budgets.delete(manager(), closedFrame);
        assertRefused(FinanceRefusal.BUDGET_NOT_HERE, () -> budgets.delete(owner, hidden));
        assertRefused(
                FinanceRefusal.BUDGET_PARENT_NOT_HERE,
                () -> budgets.create(owner, yearly(category.id(), null, hidden.id(), 1)));
        assertRefused(FinanceRefusal.BUDGET_NOT_YOURS, () -> budgets.delete(owner, frame));
        budgets.delete(manager(), frame);
        budgets.delete(manager(), hidden);
    }

    /** A category stays below its parent while parts of a budget kept for the parent use it. */
    @Test
    void aCategoryWithPartsBelowAFrameStaysPut() {
        var parent = categories.create(station.id(), new CategoryDraft(null, "Equipment", CategoryDirection.EXPENSE));
        var boots = categories.create(station.id(), new CategoryDraft(parent.id(), "Boots", CategoryDirection.EXPENSE));
        var frame = budgets.create(manager(), yearly(parent.id(), null, null, 1000));
        budgets.create(manager(), yearly(boots.id(), null, frame.id(), 100));

        assertRefused(
                FinanceRefusal.CATEGORY_USED_BY_PARTS,
                () -> categories.update(boots, new CategoryDraft(null, "Boots", CategoryDirection.EXPENSE)));
        assertEquals(
                "Safety boots",
                categories
                        .update(boots, new CategoryDraft(parent.id(), "Safety boots", CategoryDirection.EXPENSE))
                        .name());
        budgets.delete(manager(), frame);
    }

    private static StationSession manager() {
        return stationSession(outsider, StationPermission.FINANCE_MANAGER);
    }

    private static StationSession foreignManager() {
        return stationSession(foreignMember, StationPermission.FINANCE_MANAGER);
    }

    private static StationMember stranger() {
        return foreignMember;
    }

    private static BudgetDraft yearly(int categoryId, Integer accountId, Integer parentId, long amount) {
        return new BudgetDraft(
                categoryId,
                accountId,
                parentId,
                null,
                amount,
                LocalDate.of(2026, 1, 1),
                null,
                BudgetInterval.YEARLY,
                null);
    }

    private static BudgetView viewOf(List<BudgetView> views, int budgetId) {
        return views.stream()
                .filter(view -> view.budget().id() == budgetId)
                .findFirst()
                .orElseThrow();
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
