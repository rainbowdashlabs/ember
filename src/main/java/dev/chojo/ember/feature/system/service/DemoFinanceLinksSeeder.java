/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.EventBudgetChoice;
import dev.chojo.ember.feature.finance.entity.EventBudgetLink;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetGuards;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * The places where the demo's finances meet the rest of the organisation, once the treasury, the appointments and the
 * federation are seeded.
 *
 * <p>The summer camp spends the camp budget of the financial year it takes place in, chosen by the station's
 * administrator, who edits appointments and sets up the finances. Where the plan has no camp budget for that year yet,
 * one is set aside on the giro account, so the camp's page shows its plan whichever day the demo is seeded on. A
 * station without the demo's association is left alone, and a camp that spends a budget already keeps it, so seeding
 * twice leaves one link.
 */
@Singleton
public class DemoFinanceLinksSeeder implements DemoPerStationSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoFinanceLinksSeeder.class);

    /** The appointment of the event seeder that spends a budget. */
    static final String CAMP = "Zeltlager";

    private static final String CAMP_CATEGORY = "Zeltlager";
    private static final String GIRO = "Girokonto";
    private static final long CAMP_SPENDING_CENTS = 120_000;
    private static final long CAMP_INCOME_CENTS = 80_000;

    private final FinanceHolderRepository holders;
    private final FinanceEventBudgetService eventBudgets;
    private final FinanceEventBudgetGuards guards;
    private final FinanceBudgetService budgets;
    private final FinanceAccessService access;
    private final FinanceCategoryRepository categories;
    private final FinanceAccountRepository accounts;
    private final EventRepository events;
    private final DemoSessions sessions;

    @Inject
    public DemoFinanceLinksSeeder(
            FinanceHolderRepository holders,
            FinanceEventBudgetService eventBudgets,
            FinanceEventBudgetGuards guards,
            FinanceBudgetService budgets,
            FinanceAccessService access,
            FinanceCategoryRepository categories,
            FinanceAccountRepository accounts,
            EventRepository events,
            DemoSessions sessions) {
        this.holders = holders;
        this.eventBudgets = eventBudgets;
        this.guards = guards;
        this.budgets = budgets;
        this.access = access;
        this.categories = categories;
        this.accounts = accounts;
        this.events = events;
        this.sessions = sessions;
    }

    @Override
    public int order() {
        return FEDERATED_MODULES;
    }

    @Override
    public void seedStation(DemoRunContext run, DemoStationContext station) {
        int stationId = station.stationId();
        boolean treasury = holders.findByStation(stationId).stream()
                .anyMatch(holder -> DemoFinanceSeeder.HOLDER.equals(holder.name()));
        var camp = events.findByStation(stationId).stream()
                .filter(event -> CAMP.equals(event.name()))
                .findFirst();
        if (!treasury || camp.isEmpty()) return;
        var manager = sessions.of(station.station(), station.adminMember().id());
        var link = guards.requireEvent(manager, camp.get().id());
        if (eventBudgets.ofEvent(manager, link).linked()) return;
        var budgetId = campBudget(station, manager, link, camp.get());
        if (budgetId.isEmpty()) {
            log.info(
                    "Demo: Station {} has no camp category or giro account, its summer camp spends no budget",
                    stationId);
            return;
        }
        eventBudgets.chooseForEvent(manager, link, budgetId.get());
        log.info("Demo: The summer camp of station {} spends budget {}", stationId, budgetId.get());
    }

    /** The camp budget of the camp's financial year, set aside on the giro account where the plan has none. */
    private Optional<Integer> campBudget(
            DemoStationContext station, StationSession manager, EventBudgetLink link, StationEvent camp) {
        var planned = eventBudgets.choicesFor(manager, link).stream()
                .filter(choice -> CAMP_CATEGORY.equals(choice.categoryName()))
                .map(EventBudgetChoice::budgetId)
                .findFirst();
        if (planned.isPresent()) return planned;
        int stationId = station.stationId();
        var category = categories.findByStation(stationId).stream()
                .filter(found -> CAMP_CATEGORY.equals(found.name()))
                .map(FinanceCategory::id)
                .findFirst();
        var giro = accounts.findByStation(stationId).stream()
                .filter(found -> GIRO.equals(found.name()))
                .map(FinanceAccount::id)
                .findFirst();
        if (category.isEmpty() || giro.isEmpty()) return Optional.empty();
        var day = camp.startTime()
                .atZone(StationFormat.timezoneOf(station.station()))
                .toLocalDate();
        int year = categories.settings(stationId).yearOf(day).year();
        var created = budgets.create(
                access.actorOf(manager),
                new BudgetDraft(
                        category.get(), giro.get(), null, CAMP, year, CAMP_SPENDING_CENTS, CAMP_INCOME_CENTS, null));
        return Optional.of(created.id());
    }
}
