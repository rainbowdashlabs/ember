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
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetGuards;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import dev.chojo.ember.feature.inventory.repository.ProcurementRepository;
import dev.chojo.ember.feature.inventory.service.ProcurementInvoiceService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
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
 *
 * <p>Two of the open procurements are ordered against the gear budget of the financial year running today, set aside on
 * the giro account where the plan has none: the first with a price set by hand, the second bought on the outfitter's
 * open invoice, linked by the treasurer, so the budget plan shows both as ordered. A station whose procurements name a budget already is left
 * as it is.
 *
 * <p>The youth warden then asks the camp's participation fee of its campers into the youth fund, and the treasurer
 * ties the camp's checklist to it and bills the federation partner's campers with a collective invoice
 * ({@link DemoCampFees}).
 */
@Singleton
public class DemoFinanceLinksSeeder implements DemoPerStationSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoFinanceLinksSeeder.class);

    /** The appointment of the event seeder that spends a budget. */
    static final String CAMP = "Zeltlager";

    private static final String CAMP_CATEGORY = "Zeltlager";
    private static final String GEAR_CATEGORY = "Ausrüstung";
    private static final String GEAR_BUDGET = "Ersatzbeschaffung";
    private static final String OUTFITTER = "Feuerwehrbedarf Müller GmbH";
    private static final long GEAR_SPENDING_CENTS = 150_000;
    private static final long PRICE_BY_HAND_CENTS = 3_490;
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
    private final ProcurementRepository procurements;
    private final ProcurementInvoiceService procurementFinances;
    private final FinanceInvoiceService invoices;
    private final DemoCampFees campFees;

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
            DemoSessions sessions,
            ProcurementRepository procurements,
            ProcurementInvoiceService procurementFinances,
            FinanceInvoiceService invoices,
            DemoCampFees campFees) {
        this.campFees = campFees;
        this.procurements = procurements;
        this.procurementFinances = procurementFinances;
        this.invoices = invoices;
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
        if (!treasury) return;
        var manager = sessions.of(station.station(), station.adminMember().id());
        orderGear(station, manager);
        if (camp.isEmpty()) return;
        var campDay = camp.get()
                .startTime()
                .atZone(StationFormat.timezoneOf(station.station()))
                .toLocalDate();
        spendCampBudget(station, manager, camp.get(), campDay);
        askCampFee(station, camp.get(), campDay);
    }

    /** Lets the camp spend the camp budget of its financial year, unless it spends one already. */
    private void spendCampBudget(
            DemoStationContext station, StationSession manager, StationEvent camp, LocalDate campDay) {
        int stationId = station.stationId();
        var link = guards.requireEvent(manager, camp.id());
        if (eventBudgets.ofEvent(manager, link).linked()) return;
        var budgetId = campBudget(station, manager, link, campDay);
        if (budgetId.isEmpty()) {
            log.info(
                    "Demo: Station {} has no camp category or giro account, its summer camp spends no budget",
                    stationId);
            return;
        }
        eventBudgets.chooseForEvent(manager, link, budgetId.get());
        log.info("Demo: The summer camp of station {} spends budget {}", stationId, budgetId.get());
    }

    /** Lets the youth warden ask the camp's fee into the youth fund of the giro account, in the camp's category. */
    private void askCampFee(DemoStationContext station, StationEvent camp, LocalDate campDay) {
        var team = station.members().betreuer();
        var category = categoryNamed(station.stationId(), CAMP_CATEGORY);
        var giro = giroOf(station.stationId());
        if (team.size() <= DemoFinanceSeeder.TREASURER_PLACE || category.isEmpty() || giro.isEmpty()) return;
        campFees.collect(
                station,
                team.get(DemoDocumentTemplateSeeder.WARDEN_PLACE),
                team.get(DemoFinanceSeeder.TREASURER_PLACE),
                camp,
                campDay,
                giro.get(),
                category.get());
    }

    /**
     * Orders the first two open procurements without a budget against the gear budget: one priced by hand, one bought
     * on the outfitter's open invoice, which the treasurer links since she reads it.
     */
    private void orderGear(DemoStationContext station, StationSession manager) {
        int stationId = station.stationId();
        if (procurements.findByStation(stationId).stream().anyMatch(order -> order.budgetId() != null)) return;
        var open = procurements.findOpen(stationId).stream()
                .filter(order -> order.invoiceId() == null && order.reimbursementId() == null)
                .limit(2)
                .toList();
        if (open.isEmpty()) return;
        var budgetId = gearBudget(station, manager);
        if (budgetId.isEmpty()) {
            log.info("Demo: Station {} has no gear category or giro account, no procurement is ordered", stationId);
            return;
        }
        for (var order : open) {
            if (order.orderedAt() == null)
                procurements.setOrdered(order.id(), manager.member().id());
            procurementFinances.chooseBudget(manager, order, budgetId.get());
        }
        procurementFinances.setPrice(open.getFirst(), PRICE_BY_HAND_CENTS);
        var team = station.members().betreuer();
        if (open.size() > 1 && team.size() > DemoFinanceSeeder.TREASURER_PLACE) {
            var treasurer = sessions.of(
                    station.station(),
                    team.get(DemoFinanceSeeder.TREASURER_PLACE).id());
            outfittersOpenInvoice(treasurer)
                    .ifPresent(invoiceId -> procurementFinances.link(treasurer, open.get(1), invoiceId));
        }
        log.info(
                "Demo: {} procurements of station {} are ordered against budget {}",
                open.size(),
                stationId,
                budgetId.get());
    }

    /** The outfitter's incoming invoice that still waits for payment. */
    private Optional<Integer> outfittersOpenInvoice(StationSession manager) {
        return invoices.invoices(manager).stream()
                .map(InvoiceView::invoice)
                .filter(invoice -> invoice.direction() == InvoiceDirection.INCOMING
                        && invoice.status() == InvoiceStatus.OPEN
                        && OUTFITTER.equals(invoice.counterpartyName()))
                .map(FinanceInvoice::id)
                .findFirst();
    }

    /** The gear budget of the financial year running today, set aside on the giro account where the plan has none. */
    private Optional<Integer> gearBudget(DemoStationContext station, StationSession manager) {
        var planned = procurementFinances.budgetChoices(manager).stream()
                .filter(choice -> GEAR_CATEGORY.equals(choice.categoryName()))
                .map(EventBudgetChoice::budgetId)
                .findFirst();
        if (planned.isPresent()) return planned;
        int stationId = station.stationId();
        var category = categoryNamed(stationId, GEAR_CATEGORY);
        var giro = giroOf(stationId);
        if (category.isEmpty() || giro.isEmpty()) return Optional.empty();
        int year = categories
                .settings(stationId)
                .yearOf(StationFormat.today(station.station()))
                .year();
        var created = budgets.create(
                access.actorOf(manager),
                new BudgetDraft(category.get(), giro.get(), null, GEAR_BUDGET, year, GEAR_SPENDING_CENTS, 0, null));
        return Optional.of(created.id());
    }

    private Optional<Integer> categoryNamed(int stationId, String name) {
        return categories.findByStation(stationId).stream()
                .filter(found -> name.equals(found.name()))
                .map(FinanceCategory::id)
                .findFirst();
    }

    private Optional<Integer> giroOf(int stationId) {
        return accounts.findByStation(stationId).stream()
                .filter(found -> GIRO.equals(found.name()))
                .map(FinanceAccount::id)
                .findFirst();
    }

    /** The camp budget of the camp's financial year, set aside on the giro account where the plan has none. */
    private Optional<Integer> campBudget(
            DemoStationContext station, StationSession manager, EventBudgetLink link, LocalDate campDay) {
        var planned = eventBudgets.choicesFor(manager, link).stream()
                .filter(choice -> CAMP_CATEGORY.equals(choice.categoryName()))
                .map(EventBudgetChoice::budgetId)
                .findFirst();
        if (planned.isPresent()) return planned;
        int stationId = station.stationId();
        var category = categoryNamed(stationId, CAMP_CATEGORY);
        var giro = giroOf(stationId);
        if (category.isEmpty() || giro.isEmpty()) return Optional.empty();
        int year = categories.settings(stationId).yearOf(campDay).year();
        var created = budgets.create(
                access.actorOf(manager),
                new BudgetDraft(
                        category.get(), giro.get(), null, CAMP, year, CAMP_SPENDING_CENTS, CAMP_INCOME_CENTS, null));
        return Optional.of(created.id());
    }
}
