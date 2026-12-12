/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.attendance.service.AttendanceTemplateGuards;
import dev.chojo.ember.feature.checklist.repository.ChecklistRepository;
import dev.chojo.ember.feature.checklist.service.ChecklistService;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.events.repository.EventRegistrationFieldRepository;
import dev.chojo.ember.feature.events.repository.EventTemplateRepository;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.events.service.EventGroupGuards;
import dev.chojo.ember.feature.events.service.EventRegistrationFieldService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.feed.repository.StationCalendarFeedRepository;
import dev.chojo.ember.feature.feed.service.FeedCategoryFilter;
import dev.chojo.ember.feature.feed.service.StationCalendarFeedService;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.PartnerSignUpPayment;
import dev.chojo.ember.feature.finance.entity.PartnerSignUpState;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceEventBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerBillingRepository;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceAddressBookService;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetGuards;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceInboxArrivals;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementService;
import dev.chojo.ember.feature.finance.service.PartnerSignUpBillingService;
import dev.chojo.ember.feature.finance.service.PaymentCodeService;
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
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * The links of the demo's finances to the rest of the organisation: on every demo station the summer camp spends the
 * camp budget of the financial year it takes place in, which the camp's page shows with its plan and use to the
 * station's administrator, two open procurements are ordered against the gear budget, the youth warden asks the camp's
 * participation fee into the youth fund with paid, part-paid and open sign-ups and a checklist column tied to it, the federation partner's campers are
 * billed with a collective invoice, and seeding twice leaves one link, one budget, one fee and one invoice.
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
    private static ChecklistService checklists;
    private static PartnerSignUpBillingService billing;
    private static final EmailService MAIL = mock(EmailService.class);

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
                                new FeedCategoryFilter(
                                        new EventCategoryService(eventCategoryRepo, restrictionService))),
                        new EventCategoryService(eventCategoryRepo, restrictionService))
                .seed(run);
        var finance = financeDemo(run.primaryStation().station(), Clock.systemUTC(), MAIL);
        finance.seeder().seed(run);
        federateWithAPartner();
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
                finance.invoices(),
                campFees(finance));
        seeder.seed(run);
    }

    /** A partner station with two members, federated with every demo station as the demo's Partnerwache is. */
    private static void federateWithAPartner() {
        var partner = stationRepo.create("JF Partnerwache", UUID.randomUUID());
        for (var name : List.of("Emma", "Felix")) {
            var account = accountRepo.create(name.toLowerCase() + "@partner.test", name, "Gast");
            var member = stationMemberRepo.create(partner.id(), account.id());
            stationMemberRepo.setUserType(member.id(), StationUserType.MEMBER);
        }
        var federation = new FederationRepository();
        for (var station : run.stations()) {
            var row = federation.createPartner(station.stationId(), partner.uid(), null, null, null);
            federation.activatePartner(row.id(), "partner-key");
        }
    }

    private static DemoCampFees campFees(FinanceDemo finance) {
        var federation = new EventFederationRepository();
        checklists = new ChecklistService(
                new ChecklistRepository(),
                stationMemberRepo,
                memberGroupRepo,
                userTagRepo,
                eventRegistrationRepo,
                privateTags,
                new FinanceDuesRepository());
        billing = new PartnerSignUpBillingService(
                new FinanceDuesRepository(),
                new FinanceBookingRepository(),
                new FinancePartnerBillingRepository(),
                eventRepo,
                federation,
                new FederationRepository(),
                access,
                finance::documents,
                new FinanceAddressBookRepository(),
                new FinanceAddressBookService(
                        new FinanceAddressBookRepository(),
                        access,
                        new PaymentCodeService(),
                        financeChanges(),
                        new DomainEventBus(Set.of())),
                stationRepo);
        return new DemoCampFees(
                finance.dues(),
                new EventDuesService(
                        finance.dues(),
                        new FinanceDuesRepository(),
                        eventRepo,
                        eventRegistrationRepo,
                        stationMemberRepo,
                        occurrenceCalendar,
                        new dev.chojo.ember.feature.events.repository.EventGroupRepository(),
                        new dev.chojo.ember.feature.events.repository.EventGroupRegistrationRepository()),
                billing,
                checklists,
                eventRegistrationRepo,
                federation,
                new FederationRepository(),
                stationRepo,
                stationMemberRepo,
                categoryRepo,
                new FinanceFundRepository(),
                sessions);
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

    /**
     * The youth warden, who runs appointments, asks the camp's fee of its four campers into the youth fund, where the
     * treasurer, who does not, takes the payments: one paid in full, one in part and two still owe it. The camp's
     * checklist follows its sign-ups, and its paid column, tied to the fee, ticks the one who paid in full.
     */
    @Test
    void theCampAsksItsFee() {
        for (var station : run.stations()) {
            var camp = campOf(station);
            var plan = feeOf(station);
            var youthFund = new FinanceFundRepository()
                    .findByAccount(Objects.requireNonNull(plan.accountId())).stream()
                            .filter(fund -> DemoFinanceSeeder.YOUTH_CASH_FUND.equals(fund.name()))
                            .findFirst()
                            .orElseThrow();
            assertEquals(Integer.valueOf(youthFund.id()), plan.fundId());
            var entries = new FinanceDuesRepository()
                    .findEntries(plan.id()).stream()
                            .sorted(Comparator.comparingInt(FinanceDuesEntry::id))
                            .toList();
            assertEquals(DemoCampFees.CAMPERS, entries.size());
            assertEquals(DuesStatus.PAID, entries.get(0).status());
            assertEquals(DuesStatus.OPEN, entries.get(1).status());
            assertTrue(entries.get(1).paidCents() > 0, "the second camper paid in part");
            assertTrue(entries.subList(2, entries.size()).stream()
                    .allMatch(entry -> entry.status() == DuesStatus.OPEN && entry.paidCents() == 0));

            var checklist = checklists.findSummaries(station.stationId()).stream()
                    .filter(found -> DemoFinanceLinksSeeder.CAMP.equals(found.name()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("the camp has a checklist"));
            assertEquals(
                    camp.id(), checklists.findById(checklist.id()).orElseThrow().sourceEventId());
            var paidColumn = checklists.findColumns(checklist.id()).stream()
                    .filter(column -> DemoCampFees.PAID_COLUMN.equals(column.label()))
                    .findFirst()
                    .orElseThrow();
            assertEquals(Integer.valueOf(plan.id()), paidColumn.duesPlanId());
            var rows = checklists.findEntries(checklist.id(), false);
            assertEquals(DemoCampFees.CAMPERS, rows.size());
            var ticked = checklists.findCells(checklist.id()).stream()
                    .filter(cell -> cell.columnId() == paidColumn.id() && cell.checked())
                    .map(cell -> rows.stream()
                            .filter(row -> row.id() == cell.entryId())
                            .findFirst()
                            .orElseThrow()
                            .memberId())
                    .toList();
            assertEquals(List.of(entries.getFirst().memberId()), ticked);
        }
    }

    /**
     * The partner's two members signed up for the camp, and the treasurer billed the partner for both with one
     * collective invoice, which the organisers see as open; no mail went out for it.
     */
    @Test
    void thePartnerIsBilledCollectively() {
        for (var station : run.stations()) {
            var camp = campOf(station);
            var states = billing.paymentsOf(station.stationId(), camp.id(), dayOf(station, camp)).stream()
                    .map(PartnerSignUpPayment::state)
                    .toList();
            assertEquals(List.of(PartnerSignUpState.OPEN, PartnerSignUpState.OPEN), states);
        }
        verify(MAIL, never()).sendFinanceDocument(anyInt(), anyString(), any(), any(), any(), any(), any(), any());
    }

    /**
     * A second run leaves the camp's budget, its fee, its checklist, its collective invoice and the ordered
     * procurements as they are and sets no budget aside.
     */
    @Test
    void seedingTwiceLeavesOneLink() {
        var before = run.stations().stream()
                .mapToInt(
                        station -> budgetRepo.findByStation(station.stationId()).size())
                .sum();
        var billedBefore = billedCount();

        seeder.seed(run);

        var after = run.stations().stream()
                .mapToInt(
                        station -> budgetRepo.findByStation(station.stationId()).size())
                .sum();
        assertEquals(before, after);
        assertEquals(billedBefore, billedCount());
        for (var station : run.stations()) {
            var camp = campOf(station);
            assertEquals(
                    1,
                    new FinanceDuesRepository()
                            .findFollowing(camp.id(), dayOf(station, camp))
                            .size());
            assertEquals(
                    1,
                    checklists.findSummaries(station.stationId()).stream()
                            .filter(found -> DemoFinanceLinksSeeder.CAMP.equals(found.name()))
                            .count());
        }
    }

    private static int billedCount() {
        return run.stations().stream()
                .mapToInt(station -> {
                    var camp = campOf(station);
                    return new FinancePartnerBillingRepository()
                            .findByEventDate(camp.id(), dayOf(station, camp))
                            .size();
                })
                .sum();
    }

    private static FinanceDuesPlan feeOf(DemoStationContext station) {
        var camp = campOf(station);
        var plans = new FinanceDuesRepository().findFollowing(camp.id(), dayOf(station, camp));
        assertEquals(1, plans.size());
        assertEquals(DemoCampFees.FEE, plans.getFirst().name());
        return plans.getFirst();
    }

    private static LocalDate dayOf(DemoStationContext station, StationEvent camp) {
        return camp.startTime()
                .atZone(StationFormat.timezoneOf(station.station()))
                .toLocalDate();
    }

    private static StationEvent campOf(DemoStationContext station) {
        return eventRepo.findByStation(station.stationId()).stream()
                .filter(event -> DemoFinanceLinksSeeder.CAMP.equals(event.name()))
                .findFirst()
                .orElseThrow();
    }
}
