/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.attendance.service.AttendanceTemplateGuards;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventRegistrationFieldRepository;
import dev.chojo.ember.feature.events.repository.EventTemplateRepository;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.events.service.EventGroupGuards;
import dev.chojo.ember.feature.events.service.EventRegistrationFieldService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.feed.repository.StationCalendarFeedRepository;
import dev.chojo.ember.feature.feed.service.FeedCategoryFilter;
import dev.chojo.ember.feature.feed.service.StationCalendarFeedService;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceEventBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetGuards;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceInboxArrivals;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementService;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.service.ProcurementInvoiceService;
import dev.chojo.ember.feature.inventory.service.ProcurementPrices;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The links of the demo's finances to the rest of the organisation: on every demo station the summer camp spends the
 * camp budget of the financial year it takes place in, which the camp's page shows with its plan and use to the
 * station's administrator, two open procurements are ordered against the gear budget, and seeding twice leaves one
 * link and one budget.
 */
class DemoFinanceLinksSeederTest extends DemoTestBase {
    private static final FinanceBudgetRepository budgetRepo = new FinanceBudgetRepository();
    private static final FinanceCategoryRepository categoryRepo = new FinanceCategoryRepository();
    private static final FinanceEventBudgetGuards GUARDS =
            new FinanceEventBudgetGuards(new FinanceEventBudgetRepository());

    private static DemoRunContext run;
    private static DemoFinanceLinksSeeder seeder;
    private static FinanceEventBudgetService eventBudgets;
    private static DemoSessions sessions;
    private static FinanceBudgetService budgets;
    private static FinanceAccessService access;

    @BeforeAll
    static void seedTheLinks() {
        run = seedDemoStations();
        var clock = new DemoClock(Clock.systemUTC());
        var events = newEventServices(new DomainEventBus(Set.of()));
        new DemoEventSeeder(
                        eventCategoryRepo,
                        eventRegistrationRepo,
                        eventFieldRepo,
                        attendanceRepo,
                        events.crud(),
                        new EventTemplateService(
                                new EventTemplateRepository(),
                                attendanceRepo,
                                memberEligibility,
                                new AttendanceTemplateGuards(attendanceRepo)),
                        events.restriction(),
                        new EventRegistrationFieldService(new EventRegistrationFieldRepository(), memberEligibility),
                        events.registration(),
                        clock,
                        new StationCalendarFeedService(
                                new StationCalendarFeedRepository(),
                                new FeedCategoryFilter(new EventCategoryService(eventCategoryRepo))))
                .seed(run);
        var finance = financeDemo(run.primaryStation().station(), Clock.systemUTC(), mock(EmailService.class));
        finance.seeder().seed(run);
        for (var station : run.stations()) {
            var bags = inventoryRepo.create(station.stationId(), "Sporttasche", InventoryType.INTERNAL, true);
            procurementRepo.create(station.stationId(), bags.id(), null, null, "Sporttasche fehlt", null, null, null);
            procurementRepo.create(station.stationId(), bags.id(), null, null, "Sporttasche fehlt", null, null, null);
        }
        access = new FinanceAccessService(
                new FinanceAccountRepository(), new FinanceFundRepository(), restrictionService, budgetRepo);
        budgets = new FinanceBudgetService(
                budgetRepo,
                categoryRepo,
                new FinanceAccountRepository(),
                new FinanceBookingRepository(),
                access,
                restrictionService,
                stationRepo,
                financeChanges());
        eventBudgets = new FinanceEventBudgetService(
                new FinanceEventBudgetRepository(),
                budgetRepo,
                budgets,
                categoryRepo,
                access,
                stationRepo,
                new EventVisibility(events.crud(), events.restriction(), new GuardianPolicy(stationMemberRepo)),
                mock(EventGroupGuards.class));
        sessions = new DemoSessions(accountRepo, stationMemberRepo, memberPermissionResolver);
        var procurementFinances = new ProcurementInvoiceService(
                procurementRepo,
                finance.invoices(),
                new ProcurementPrices(procurementRepo),
                new ModuleAvailability(stationRepo, clusterRepo),
                mock(FinanceInboxArrivals.class),
                mock(FinanceReimbursementService.class),
                eventBudgets);
        seeder = new DemoFinanceLinksSeeder(
                new FinanceHolderRepository(),
                eventBudgets,
                GUARDS,
                budgets,
                access,
                categoryRepo,
                new FinanceAccountRepository(),
                eventRepo,
                sessions,
                procurementRepo,
                procurementFinances,
                finance.invoices());
        seeder.seed(run);
    }

    /** The links come after the treasury, the appointments and the federation. */
    @Test
    void runsAfterTheFederatedModules() {
        assertEquals(DemoSeeder.FEDERATED_MODULES, seeder.order());
    }

    /**
     * The camp spends a budget of its own financial year on the camp's category, and its page shows the plan and
     * the use to the administrator, who sets up the finances.
     */
    @Test
    void theCampSpendsItsBudget() {
        for (var station : run.stations()) {
            var camp = campOf(station);
            var manager = sessions.of(station.station(), station.adminMember().id());
            var shown = eventBudgets.ofEvent(manager, GUARDS.requireEvent(manager, camp.id()));
            assertTrue(shown.linked());
            assertTrue(shown.mayChoose());
            var view = Objects.requireNonNull(shown.budget(), "the administrator sees the camp's budget");
            var day = camp.startTime()
                    .atZone(StationFormat.timezoneOf(station.station()))
                    .toLocalDate();
            assertEquals(
                    categoryRepo.settings(station.stationId()).yearOf(day).year(),
                    view.budget().year());
            assertEquals(
                    DemoFinanceLinksSeeder.CAMP,
                    categoryRepo
                            .findById(view.budget().categoryId())
                            .orElseThrow()
                            .name());
            assertNotNull(view.spending().usedCents(), "the administrator sees how much of it is used");
        }
    }

    /**
     * Two open procurements are ordered against the gear budget of the financial year running today, one bought on the
     * outfitter's open invoice, and the budget plan shows the administrator what is ordered against it.
     */
    @Test
    void procurementsAreOrderedAgainstTheGearBudget() {
        for (var station : run.stations()) {
            var ordered = procurementRepo.findByStation(station.stationId()).stream()
                    .filter(order -> order.budgetId() != null)
                    .toList();
            assertEquals(2, ordered.size());
            assertTrue(ordered.stream().allMatch(order -> order.orderedAt() != null));
            assertEquals(
                    1,
                    ordered.stream().filter(order -> order.invoiceId() != null).count(),
                    "one is bought on the outfitter's invoice");
            int budgetId = Objects.requireNonNull(ordered.getFirst().budgetId());
            var manager = sessions.of(station.station(), station.adminMember().id());
            var view = budgets.budgets(access.actorOf(manager), null).stream()
                    .filter(found -> found.budget().id() == budgetId)
                    .findFirst()
                    .orElseThrow();
            assertEquals(
                    "Ausrüstung",
                    categoryRepo
                            .findById(view.budget().categoryId())
                            .orElseThrow()
                            .name());
            assertTrue(Objects.requireNonNull(view.spending().orderedCents()) > 0, "the plan shows what is ordered");
        }
    }

    /** A second run leaves the camp's budget and the ordered procurements as they are and sets no budget aside. */
    @Test
    void seedingTwiceLeavesOneLink() {
        var before = run.stations().stream()
                .mapToInt(
                        station -> budgetRepo.findByStation(station.stationId()).size())
                .sum();

        seeder.seed(run);

        var after = run.stations().stream()
                .mapToInt(
                        station -> budgetRepo.findByStation(station.stationId()).size())
                .sum();
        assertEquals(before, after);
    }

    private static StationEvent campOf(DemoStationContext station) {
        return eventRepo.findByStation(station.stationId()).stream()
                .filter(event -> DemoFinanceLinksSeeder.CAMP.equals(event.name()))
                .findFirst()
                .orElseThrow();
    }
}
