/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.events.entity.EventGroupDetails;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventGroupGuards;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.EventBudgetChoice;
import dev.chojo.ember.feature.finance.entity.EventBudgetLink;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.ReimbursementEvent;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceEventBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The budget an appointment or event group spends: chosen by whoever edits appointments among the budgets of its
 * financial year they read, shown to everybody who sees the appointment as far as the plan shows it to them, taken
 * over by a part of a group without its own in the same year, and the appointments a reimbursement may name.
 */
class FinanceEventBudgetServiceTest extends RepositoryTestBase {
    private static final Instant JUNE = Instant.parse("2026-06-01T08:00:00Z");
    private static final FinanceBudgetRepository budgetRepo = new FinanceBudgetRepository();
    private static final FinanceEventBudgetRepository links = new FinanceEventBudgetRepository();
    private static final FinanceEventBudgetGuards guards = new FinanceEventBudgetGuards(links);
    private static final EventGroupRepository groups = new EventGroupRepository();
    private static final List<Account> people = new ArrayList<>();

    private static FinanceEventBudgetService service;
    private static EventRestrictionService eventRestrictions;
    private static Station station;
    private static Station elsewhere;
    private static StationMember treasurer;
    private static StationMember editor;
    private static StationMember bystander;
    private static StationMember owner;
    private static StationMember stranger;
    private static FinanceAccount giro;
    private static FinanceAccount cash;
    private static FinanceCategoryService categories;
    private static FinanceCategory camp;
    private static FinanceCategory gear;
    private static int giroFund;

    @BeforeAll
    static void setup() {
        var accounts = new FinanceAccountRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var access = new FinanceAccessService(accounts, new FinanceFundRepository(), restrictionService, budgetRepo);
        var budgets = new FinanceBudgetService(
                budgetRepo,
                categoryRepo,
                accounts,
                new FinanceBookingRepository(),
                access,
                restrictionService,
                stationRepo,
                financeChanges());
        var events = newEventServices(new DomainEventBus(Set.of()));
        eventRestrictions = events.restriction();
        service = new FinanceEventBudgetService(
                links,
                budgetRepo,
                budgets,
                categoryRepo,
                access,
                stationRepo,
                new EventVisibility(events.crud(), events.restriction(), new GuardianPolicy(stationMemberRepo)),
                mock(EventGroupGuards.class));
        station = stationRepo.create("Finance Event Budget Station");
        stationRepo.updateTimezone(station.id(), "Europe/Berlin");
        elsewhere = stationRepo.create("Finance Event Budget Elsewhere");
        treasurer = person(station, "treasurer", "Tara");
        editor = person(station, "editor", "Emil");
        bystander = person(station, "bystander", "Bea");
        owner = person(station, "owner", "Olli");
        stranger = person(elsewhere, "stranger", "Sina");
        var setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                new FinanceBookingRepository(),
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        giro = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Giro", AccountKind.CASH, null, null, null, false),
                        only(treasurer),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        cash = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Kasse", AccountKind.CASH, null, null, null, false),
                        RestrictionAudience.empty(),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        giroFund =
                new FinanceFundRepository().findByAccount(giro.id()).getFirst().id();
        categories = new FinanceCategoryService(
                categoryRepo,
                budgetRepo,
                new FinanceBookingRepository(),
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        camp = categories.create(station.id(), new CategoryDraft(null, "Zeltlager", CategoryDirection.BOTH));
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        people.forEach(person -> accountRepo.delete(person.id()));
    }

    /**
     * Whoever edits appointments and reads the budget chooses it; the treasurer then sees its plan and use on the
     * appointment, an owner who reads no account its plan without the use, an editor who reads no account only that a
     * budget is chosen, and a member without either nothing. Removing it leaves the appointment without one.
     */
    @Test
    void anEditorChoosesTheBudgetOfAnAppointment() {
        var event = event(station, "Sommerlager", JUNE);
        var budget = budget(camp, "Lager", 2026);
        restrictionService.setAudience(RestrictionType.FINANCE_BUDGET_OWNERS, budget.id(), only(owner));

        var chosen = service.chooseForEvent(chooser(), link(event), budget.id());

        var view = Objects.requireNonNull(chosen.budget());
        assertEquals(budget.id(), view.budget().id());
        assertEquals("Zeltlager", chosen.categoryName());
        assertTrue(chosen.mayChoose());
        assertFalse(chosen.fromGroup());
        var forTreasurer = service.ofEvent(stationSession(treasurer), link(event));
        assertEquals(
                0L, Objects.requireNonNull(forTreasurer.budget()).spending().usedCents());
        assertFalse(forTreasurer.mayChoose());
        var forOwner = service.ofEvent(stationSession(owner), link(event));
        assertNull(Objects.requireNonNull(forOwner.budget()).spending().usedCents(), "the owner sees the plan only");
        assertNull(
                Objects.requireNonNull(forOwner.budget()).spending().orderedCents(),
                "what is ordered is withheld with the use");
        var forEditor = service.ofEvent(stationSession(editor, StationPermission.EVENT_EDIT), link(event));
        assertTrue(forEditor.linked());
        assertNull(forEditor.budget());
        var forBystander = service.ofEvent(stationSession(bystander), link(event));
        assertFalse(forBystander.linked());
        assertNull(forBystander.budget());

        var removed = service.chooseForEvent(chooser(), link(event), null);
        assertFalse(removed.linked());
        assertNull(links.ofEvent(event.id()).orElseThrow().budgetId());
    }

    /**
     * Choosing takes editing appointments, a budget the chooser reads, and one of the appointment's own financial
     * year; an appointment or group of another station is not there.
     */
    @Test
    void choosingIsRefusedOutsideItsRules() {
        var event = event(station, "Herbstfahrt", JUNE);
        var budget = budget(gear, "Fahrt", 2026);
        var lastYear = budget(gear, "Fahrt", 2025);
        var foreign = event(elsewhere, "Fremd", JUNE);

        assertRefused(
                FinanceRefusal.EVENT_BUDGET_NOT_YOURS,
                () -> service.chooseForEvent(
                        stationSession(treasurer, StationPermission.FINANCE_MANAGER), link(event), budget.id()));
        assertRefused(
                FinanceRefusal.EVENT_BUDGET_NOT_YOURS,
                () -> service.choicesFor(stationSession(treasurer), link(event)));
        assertRefused(
                FinanceRefusal.BUDGET_NOT_HERE,
                () -> service.chooseForEvent(
                        stationSession(editor, StationPermission.EVENT_EDIT), link(event), budget.id()));
        assertRefused(
                FinanceRefusal.BUDGET_NOT_OF_EVENT_YEAR,
                () -> service.chooseForEvent(chooser(), link(event), lastYear.id()));
        assertRefused(EventRefusal.EVENT_NOT_HERE, () -> guards.requireEvent(chooser(), foreign.id()));
        assertRefused(EventRefusal.EVENT_GROUP_NOT_HERE, () -> guards.requireGroup(chooser(), Integer.MAX_VALUE));
    }

    /**
     * The financial year follows the station's day: an appointment starting just before midnight UTC on New Year's
     * Eve takes place in the new year in Berlin, and is offered that year's budgets.
     */
    @Test
    void theYearFollowsTheStationsDay() {
        var event = event(station, "Silvesterwache", Instant.parse("2026-12-31T23:30:00Z"));
        var old = budget(gear, "Silvester alt", 2026);
        var next = budget(gear, "Silvester neu", 2027);

        var choices = service.choicesFor(chooser(), link(event));

        assertTrue(choices.stream().anyMatch(choice -> choice.budgetId() == next.id()));
        assertTrue(choices.stream().noneMatch(choice -> choice.budgetId() == old.id()));
        assertEquals(
                next.id(),
                Objects.requireNonNull(service.chooseForEvent(chooser(), link(event), next.id())
                                .budget())
                        .budget()
                        .id());
    }

    /**
     * A choice is marked where another budget the reader reads counts the same money: the same category on an
     * overlapping account. A budget on another account, the budget above, and one the reader does not read leave it
     * unmarked.
     */
    @Test
    void aSharedCategoryIsMarkedWhereTheCountingOverlaps() {
        var event = event(station, "Wettbewerb", JUNE);
        var category =
                categories.create(station.id(), new CategoryDraft(null, "Wettbewerbe", CategoryDirection.EXPENSE));
        var frame = budget(category, "Rahmen", 2026);
        var part = budgetRepo.create(
                station.id(),
                new BudgetDraft(category.id(), giro.id(), frame.id(), "Teil", 2026, 1000, 0, null, giroFund));
        var onCash = budgetRepo.create(
                station.id(),
                new BudgetDraft(
                        category.id(),
                        cash.id(),
                        null,
                        "Kasse",
                        2026,
                        1000,
                        0,
                        null,
                        new FinanceFundRepository()
                                .findByAccount(cash.id())
                                .getFirst()
                                .id()));

        var treasurerChoices = service.choicesFor(chooser(), link(event));
        assertFalse(choiceOf(treasurerChoices, part.id()).sharesCategory(), "the frame above does not count");
        assertFalse(choiceOf(treasurerChoices, frame.id()).sharesCategory());
        assertFalse(choiceOf(treasurerChoices, onCash.id()).sharesCategory(), "another account does not count");

        var second = budget(category, "Zweiter", 2026);
        var again = service.choicesFor(chooser(), link(event));
        assertTrue(choiceOf(again, second.id()).sharesCategory());
        assertTrue(choiceOf(again, part.id()).sharesCategory());
        service.chooseForEvent(chooser(), link(event), second.id());
        assertTrue(service.ofEvent(chooser(), link(event)).sharesCategory());
        var readerOfGiro = stationSession(treasurer, StationPermission.EVENT_EDIT);
        assertTrue(service.choicesFor(readerOfGiro, link(event)).stream()
                .noneMatch(choice -> choice.budgetId() == onCash.id()));
    }

    /**
     * An event group spends a budget of the year of its first part; a part without a budget of its own spends the
     * group's while it takes place in that year, and one with its own spends that.
     */
    @Test
    void aPartSpendsItsGroupsBudgetOfItsYear() {
        var group = groups.create(station.id(), new EventGroupDetails("Grundlehrgang", null, null, null, false, null));
        var set = groups.createSet(group.id(), "Teile", 1, 0);
        var first = event(station, "Teil 1", JUNE);
        var second = event(station, "Teil 2", JUNE.plusSeconds(86_400 * 7));
        var later = event(station, "Teil 3", Instant.parse("2027-02-01T08:00:00Z"));
        groups.claimPart(first.id(), set.id());
        groups.claimPart(second.id(), set.id());
        groups.claimPart(later.id(), set.id());
        var budget = budget(gear, "Lehrgang", 2026);
        var own = budget(camp, "Eigenes", 2026);

        assertTrue(service.choicesFor(chooser(), guards.requireGroup(chooser(), group.id())).stream()
                .anyMatch(choice -> choice.budgetId() == budget.id()));
        var chosen = service.chooseForGroup(chooser(), guards.requireGroup(chooser(), group.id()), budget.id());
        assertEquals(
                budget.id(), Objects.requireNonNull(chosen.budget()).budget().id());
        assertFalse(chosen.fromGroup());

        var part = service.ofEvent(chooser(), link(first));
        assertTrue(part.fromGroup());
        assertEquals(budget.id(), Objects.requireNonNull(part.budget()).budget().id());
        assertFalse(service.ofEvent(chooser(), link(later)).linked(), "a part of another year spends none");
        service.chooseForEvent(chooser(), link(second), own.id());
        var ownPart = service.ofEvent(chooser(), link(second));
        assertFalse(ownPart.fromGroup());
        assertEquals(own.id(), Objects.requireNonNull(ownPart.budget()).budget().id());

        assertFalse(service.chooseForGroup(chooser(), guards.requireGroup(chooser(), group.id()), null)
                .linked());
        var empty = groups.create(station.id(), new EventGroupDetails("Leer", null, null, null, false, null));
        assertNull(links.ofGroup(empty.id()).orElseThrow().startsAt());
        assertTrue(service.choicesFor(chooser(), guards.requireGroup(chooser(), empty.id())).stream()
                .anyMatch(choice -> choice.budgetId() == budget.id()));
    }

    /**
     * A reimbursement may name the appointments of the caller's station they see and that are not called off, found
     * by part of the name; one kept from them, one called off and one of another station are not offered, and naming
     * them is refused.
     */
    @Test
    void aReimbursementNamesAnAppointmentItsMemberSees() {
        var fair = event(station, "Stadtfest am Markt", JUNE);
        var kept = event(station, "Stadtfest intern", JUNE);
        eventRestrictions.setViewRestrictions(
                kept.id(),
                new RestrictionSelection(List.of(), List.of(), List.of(), List.of(editor.id()), RestrictionMode.OR));
        var called = event(station, "Stadtfest abgesagt", JUNE);
        eventRepo.cancelEvent(called.id(), null);
        var foreign = event(elsewhere, "Stadtfest fremd", JUNE);

        var found = service.eventsForReimbursement(stationSession(bystander), "stadtfest").stream()
                .map(ReimbursementEvent::id)
                .toList();

        assertEquals(List.of(fair.id()), found);
        assertTrue(service.eventsForReimbursement(stationSession(editor), "stadtfest").stream()
                .anyMatch(event -> event.id() == kept.id()));
        assertTrue(
                service.eventsForReimbursement(stationSession(bystander), null).size() <= 20);
        service.requireNameable(stationSession(bystander), fair.id());
        service.requireNameable(stationSession(bystander), null);
        assertRefused(
                EventRefusal.EVENT_NOT_YOURS_TO_SEE,
                () -> service.requireNameable(stationSession(bystander), kept.id()));
        assertRefused(
                GeneralRefusal.NOT_YOURS_TO_OPEN,
                () -> service.requireNameable(stationSession(bystander), foreign.id()));
        assertRefused(
                GeneralRefusal.NOT_YOURS_TO_OPEN, () -> service.requireNameable(stationSession(stranger), fair.id()));
    }

    /**
     * A procurement is ordered against a budget its manager owns, with the parts below it, or against any budget by a
     * finance manager, of the running financial year and later ones. A budget they only read is no choice and is
     * refused, and so are a past budget and one of another station.
     */
    @Test
    void procurementsAreChargedToOwnedBudgetsOnly() {
        int running = new FinanceCategoryRepository()
                .settings(station.id())
                .yearOf(StationFormat.today(station))
                .year();
        var owned = budget(gear, "Westen F7", running);
        var part = budgetRepo.create(
                station.id(),
                new BudgetDraft(gear.id(), giro.id(), owned.id(), "Helme F7", running, 100, 0, null, giroFund));
        var later = budget(gear, "Nachkauf F7", running + 1);
        var past = budget(gear, "Altbestand F7", running - 1);
        var readOnly = budget(gear, "Gelesen F7", running);
        for (var ownedByOwner : List.of(owned, later, past)) {
            restrictionService.setAudience(RestrictionType.FINANCE_BUDGET_OWNERS, ownedByOwner.id(), only(owner));
        }
        var ownerSession = stationSession(owner);
        var reader = stationSession(treasurer);
        var manager = stationSession(treasurer, StationPermission.FINANCE_MANAGER);

        var offered = service.procurementChoices(ownerSession).stream()
                .map(EventBudgetChoice::budgetId)
                .toList();
        assertTrue(offered.containsAll(List.of(owned.id(), part.id(), later.id())));
        assertFalse(offered.contains(past.id()), "a past year is over");
        assertFalse(offered.contains(readOnly.id()), "a budget of somebody else is not the owner's to charge");
        assertEquals(
                owned.id(),
                service.requireProcurementChoice(ownerSession, owned.id()).id());
        assertEquals(
                part.id(),
                service.requireProcurementChoice(ownerSession, part.id()).id());
        assertRefused(FinanceRefusal.BUDGET_NOT_HERE, () -> service.requireProcurementChoice(ownerSession, past.id()));
        assertRefused(
                FinanceRefusal.BUDGET_NOT_HERE, () -> service.requireProcurementChoice(ownerSession, readOnly.id()));

        assertTrue(
                service.procurementChoices(reader).stream().noneMatch(choice -> choice.budgetId() == readOnly.id()),
                "reading a budget is not enough");
        assertRefused(FinanceRefusal.BUDGET_NOT_HERE, () -> service.requireProcurementChoice(reader, readOnly.id()));
        assertRefused(FinanceRefusal.BUDGET_NOT_HERE, () -> service.requireProcurementChoice(reader, owned.id()));

        assertTrue(service.procurementChoices(manager).stream().anyMatch(choice -> choice.budgetId() == readOnly.id()));
        assertEquals(
                readOnly.id(),
                service.requireProcurementChoice(manager, readOnly.id()).id());
        assertRefused(
                FinanceRefusal.BUDGET_NOT_HERE,
                () -> service.requireProcurementChoice(
                        stationSession(stranger, StationPermission.FINANCE_MANAGER), readOnly.id()));
    }

    private static EventBudgetLink link(StationEvent event) {
        return guards.requireEvent(chooser(), event.id());
    }

    private static StationSession chooser() {
        return stationSession(treasurer, StationPermission.EVENT_EDIT, StationPermission.FINANCE_MANAGER);
    }

    private static FinanceBudget budget(FinanceCategory category, String name, int year) {
        return budgetRepo.create(
                station.id(), new BudgetDraft(category.id(), giro.id(), null, name, year, 50_000, 0, null, giroFund));
    }

    private static StationEvent event(Station at, String name, Instant start) {
        return eventRepo.create(
                at.id(),
                name,
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(3600),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    private static EventBudgetChoice choiceOf(List<EventBudgetChoice> choices, int budgetId) {
        return choices.stream()
                .filter(choice -> choice.budgetId() == budgetId)
                .findFirst()
                .orElseThrow();
    }

    private static StationMember person(Station at, String key, String firstName) {
        var account = accountRepo.create("event-budget-" + key + "@test.com", firstName, "Tester");
        people.add(account);
        return stationMemberRepo.create(at.id(), account.id());
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }
}
