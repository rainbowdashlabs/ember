/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetInterval;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Settings, categories and budgets as they are stored. */
class FinancePlanningRepositoryTest extends RepositoryTestBase {
    private static final FinanceCategoryRepository categories = new FinanceCategoryRepository();
    private static final FinanceBudgetRepository budgets = new FinanceBudgetRepository();
    private static Station station;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("Finance Planning Station");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    /** A station without settings keeps the calendar year until it chooses another start. */
    @Test
    void settingsDefaultAndChange() {
        assertEquals(FinanceSettings.DEFAULTS, categories.settings(station.id()));

        categories.saveSettings(station.id(), new FinanceSettings(7, BudgetVisibility.ACCOUNT_READERS));
        categories.saveSettings(station.id(), new FinanceSettings(9, BudgetVisibility.PUBLIC));

        assertEquals(new FinanceSettings(9, BudgetVisibility.PUBLIC), categories.settings(station.id()));
    }

    /** Children follow their parent, names are unique below a parent, and a parent knows it has children. */
    @Test
    void categoriesNestOneLevel() {
        var gear = categories.create(station.id(), new CategoryDraft(null, "Gear", CategoryDirection.EXPENSE));
        var dues = categories.create(station.id(), new CategoryDraft(null, "Dues", CategoryDirection.INCOME));
        var boots = categories.create(station.id(), new CategoryDraft(gear.id(), "Boots", CategoryDirection.EXPENSE));

        assertEquals(
                List.of("Dues", "Gear", "Boots"),
                categories.findByStation(station.id()).stream()
                        .map(c -> c.name())
                        .toList());
        assertTrue(categories.hasChildren(gear.id()));
        assertFalse(categories.hasChildren(boots.id()));
        assertTrue(categories.nameTaken(station.id(), null, "gear", null));
        assertFalse(categories.nameTaken(station.id(), null, "gear", gear.id()));
        assertFalse(categories.nameTaken(station.id(), gear.id(), "Gear", null));

        var renamed = categories
                .update(boots.id(), new CategoryDraft(gear.id(), "Safety boots", CategoryDirection.BOTH))
                .orElseThrow();
        assertEquals(CategoryDirection.BOTH, renamed.direction());
        assertTrue(categories
                .update(Integer.MAX_VALUE, new CategoryDraft(null, "x", CategoryDirection.BOTH))
                .isEmpty());
        assertTrue(categories.setArchived(dues.id(), true));
        assertTrue(categories.findById(dues.id()).orElseThrow().archived());

        assertTrue(categories.delete(boots.id(), station.id()));
        assertTrue(categories.delete(gear.id(), station.id()));
        assertTrue(categories.delete(dues.id(), station.id()));
    }

    /** A budget is split into parts, and removing it removes its parts; its parent stays when it changes. */
    @Test
    void budgetsNestAndGoWithTheirParent() {
        var category = categories.create(station.id(), new CategoryDraft(null, "Repairs", CategoryDirection.EXPENSE));
        var holder = new FinanceHolderRepository()
                .create(station.id(), new HolderDraft("Station", null, null, null, null, null, null, null));
        var account = new FinanceAccountRepository()
                .create(station.id(), new AccountDraft(holder.id(), "Cash", AccountKind.CASH, null, null, null, false));
        var start = LocalDate.of(2026, 1, 1);

        var frame = budgets.create(
                station.id(),
                new BudgetDraft(category.id(), null, null, "Jahr", 1000, start, null, BudgetInterval.YEARLY, null));
        var part = budgets.create(
                station.id(),
                new BudgetDraft(
                        category.id(),
                        account.id(),
                        frame.id(),
                        null,
                        300,
                        start,
                        LocalDate.of(2026, 6, 30),
                        null,
                        null));

        assertEquals(frame.id(), part.parentId());
        assertEquals("", part.name());
        assertTrue(budgets.partsHangOn(category.id(), category.id()));
        assertFalse(budgets.partsHangOn(category.id(), Integer.MAX_VALUE));
        assertTrue(restrictionService
                .admittingAt(RestrictionType.FINANCE_BUDGET_OWNERS, station.id(), Integer.MAX_VALUE)
                .isEmpty());
        assertTrue(restrictionService
                .audiencesAt(RestrictionType.FINANCE_BUDGET_OWNERS, station.id())
                .isEmpty());
        var changed = budgets.update(
                        part.id(),
                        new BudgetDraft(
                                category.id(),
                                account.id(),
                                null,
                                "Zuschuss",
                                400,
                                start,
                                LocalDate.of(2026, 7, 31),
                                null,
                                null))
                .orElseThrow();
        assertEquals(frame.id(), changed.parentId());
        assertEquals(400, changed.amountCents());
        assertTrue(budgets.update(
                        Integer.MAX_VALUE,
                        new BudgetDraft(category.id(), null, null, null, 1, start, null, BudgetInterval.MONTHLY, null))
                .isEmpty());
        assertEquals(
                List.of(frame.id(), part.id()),
                budgets.findByStation(station.id()).stream().map(b -> b.id()).toList());

        assertTrue(budgets.delete(frame.id(), station.id()));
        assertTrue(budgets.findById(part.id()).isEmpty());
        categories.delete(category.id(), station.id());
    }

    /** A station goes with its categories, a parent and its child included, and their budgets. */
    @Test
    void aStationGoesWithItsNestedCategoriesAndBudgets() {
        var doomed = stationRepo.create("Finance Doomed Station");
        var parent = categories.create(doomed.id(), new CategoryDraft(null, "Parent", CategoryDirection.EXPENSE));
        var child = categories.create(doomed.id(), new CategoryDraft(parent.id(), "Child", CategoryDirection.EXPENSE));
        var frame = budgets.create(
                doomed.id(),
                new BudgetDraft(
                        parent.id(),
                        null,
                        null,
                        null,
                        100,
                        LocalDate.of(2026, 1, 1),
                        null,
                        BudgetInterval.YEARLY,
                        null));
        budgets.create(
                doomed.id(),
                new BudgetDraft(
                        child.id(),
                        null,
                        frame.id(),
                        null,
                        50,
                        LocalDate.of(2026, 1, 1),
                        null,
                        BudgetInterval.YEARLY,
                        null));

        stationRepo.delete(doomed.id());

        assertTrue(categories.findById(parent.id()).isEmpty());
        assertTrue(categories.findById(child.id()).isEmpty());
        assertTrue(budgets.findById(frame.id()).isEmpty());
    }
}
