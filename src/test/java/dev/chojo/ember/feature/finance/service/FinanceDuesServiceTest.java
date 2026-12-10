/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.DuesOwed;
import dev.chojo.ember.event.events.DuesPaid;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.checklist.entity.ChecklistCell;
import dev.chojo.ember.feature.checklist.service.ChecklistService;
import dev.chojo.ember.feature.events.entity.EventGroupDetails;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupRegistrationRepository;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ClaimAction;
import dev.chojo.ember.feature.finance.entity.DuesEntryAction;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.entity.FinanceOwnDues;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.SignUpPayment;
import dev.chojo.ember.feature.finance.entity.SignUpPaymentState;
import dev.chojo.ember.feature.finance.handler.EventDuesAnswerHandler;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.entity.TagVisibility;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Membership dues: a plan makes an entry per member at the lowest rate of their groups, payments add up and are
 * undone through the dues only, dues are let go, and only the readers of the account and the member themselves
 * see them.
 */
class FinanceDuesServiceTest extends RepositoryTestBase {
    private static final LocalDate DUE = LocalDate.of(2027, 3, 31);
    private static final List<DomainEvent> published = new ArrayList<>();
    private static FinanceDuesService dues;
    private static FinanceDuesGuards duesGuards;
    private static FinanceBookingService bookingService;
    private static FinanceCategoryService categories;
    private static FinanceSetupService setup;
    private static FinanceBookingRepository bookingRepo;

    private static Station station;
    private static Account keeperAccount;
    private static Account adultAccount;
    private static Account youthAccount;
    private static StationMember keeper;
    private static StationMember adult;
    private static StationMember youth;
    private static StationMember reader;
    private static StationMember payingReader;
    private static StationMember manager;
    private static Station elsewhere;
    private static int holderId;
    private static MemberGroup youthGroup;
    private static FinanceAccount account;
    private static FinanceCategory fees;
    private static FinanceCategory gear;

    @BeforeAll
    static void setup() {
        var eventBus = new DomainEventBus(Set.of(recorder(DuesOwed.class), recorder(DuesPaid.class)));
        var accounts = new FinanceAccountRepository();
        var bookings = new FinanceBookingRepository();
        bookingRepo = bookings;
        var categoryRepo = new FinanceCategoryRepository();
        var duesRepo = new FinanceDuesRepository();
        var holders = new FinanceHolderRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver);
        bookingService = new FinanceBookingService(
                bookings,
                accounts,
                categoryRepo,
                new FinanceInvoiceRepository(),
                duesRepo,
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        dues = new FinanceDuesService(
                duesRepo,
                new FinanceInvoiceRepository(),
                access,
                accounts,
                holders,
                categoryRepo,
                bookingService,
                payees,
                restrictionService,
                privateTags,
                new PaymentCodeService(),
                new GuardianPolicy(stationMemberRepo),
                eventBus);
        duesGuards = new FinanceDuesGuards(dues, new FinanceDuesRepository());
        setup = new FinanceSetupService(
                holders, accounts, bookings, restrictionService, mock(FinanceReceiptTemplates.class), financeChanges());
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookings,
                new FinanceInvoiceRepository(),
                duesRepo,
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Dues Station");
        keeperAccount = accountRepo.create("dues-keeper@test.com", "Doris", "Keeper");
        adultAccount = accountRepo.create("dues-adult@test.com", "Dieter", "Adult");
        youthAccount = accountRepo.create("dues-youth@test.com", "Dana", "Youth");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        adult = stationMemberRepo.create(station.id(), adultAccount.id());
        youth = stationMemberRepo.create(station.id(), youthAccount.id());
        reader = stationMemberRepo.create(
                station.id(),
                accountRepo.create("dues-reader@test.com", "Rita", "Reader").id());
        payingReader = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create("dues-paying-reader@test.com", "Paul", "Reader")
                        .id());
        manager = stationMemberRepo.create(
                station.id(),
                accountRepo.create("dues-manager@test.com", "Mona", "Manager").id());
        elsewhere = stationRepo.create("Finance Dues Elsewhere");
        youthGroup = memberGroupRepo.create(station.id(), "Jugend");
        memberGroupRepo.addMember(youthGroup.id(), youth.id());
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        account = setup.createAccount(
                        station.id(),
                        new AccountDraft(
                                holder.id(),
                                "Girokonto",
                                AccountKind.BANK,
                                "DE89 3704 0044 0532 0130 00",
                                null,
                                null,
                                false),
                        only(keeper),
                        new RestrictionAudience(
                                List.of(),
                                List.of(),
                                List.of(),
                                List.of(reader.id(), payingReader.id()),
                                RestrictionMode.OR),
                        SYSTEM_ACTOR)
                .account();
        holderId = holder.id();
        fees = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(adultAccount.id());
        accountRepo.delete(youthAccount.id());
    }

    @BeforeEach
    void forgetEvents() {
        published.clear();
    }

    /** Every member the payers take in owes the plan's amount, a member of a group with a rate the lower one. */
    @Test
    void aPlanMakesAnEntryPerMemberAtTheLowestRate() {
        var plan = plan("Beitrag 2027", RestrictionAudience.empty());

        var entries = dues.entries(session(keeper), plan);
        assertEquals(6, entries.size());
        assertEquals(6000L, entryOf(entries, adult).amountCents());
        assertEquals(2400L, entryOf(entries, youth).amountCents());
        assertEquals(6, plan.openCount());
        assertEquals(32_400L, plan.missingCents());
        assertTrue(published.stream()
                .anyMatch(event -> event instanceof DuesOwed owed
                        && owed.memberIds().containsAll(List.of(keeper.id(), adult.id(), youth.id()))));
        assertTrue(dues.own(session(youth)).stream()
                .anyMatch(own ->
                        own.entry().planId() == plan.id() && "Förderverein".equals(own.payee()) && own.iban() != null));
        assertTrue(dues.ownCode(session(youth), entryOf(entries, youth), null, null).length > 0);
    }

    /**
     * A member reports their open dues as paid and takes the report back; somebody else's dues are refused. Booking a
     * payment, also a part of it, or undoing one clears the report, so what is still open shows again. Paid dues and a
     * fee not asked yet cannot be reported.
     */
    @Test
    void reportedPaymentsLastUntilTheBooksAnswerThem() {
        var plan = plan("Beitrag 2029", only(adult));
        var entry = entryOf(dues.entries(session(keeper), plan), adult);
        assertNull(entry.reportedPaidAt());

        assertRefused(FinanceRefusal.DUES_ENTRY_NOT_HERE, () -> dues.reportPaid(session(youth), entry, true));
        assertNotNull(dues.reportPaid(session(adult), entry, true).reportedPaidAt());
        assertNotNull(reread(entry).reportedPaidAt(), "the books read the report");
        assertTrue(dues.own(session(adult)).stream()
                .anyMatch(own -> own.entry().id() == entry.id() && own.entry().reportedPaidAt() != null));
        assertNull(dues.reportPaid(session(adult), entry, false).reportedPaidAt());

        dues.reportPaid(session(adult), entry, true);
        var part = dues.pay(session(keeper), entry, DUE, 2000L, null);
        assertNull(reread(entry).reportedPaidAt(), "a part payment answers the report");

        dues.reportPaid(session(adult), reread(entry), true);
        dues.undoPayment(session(keeper), reread(entry), part.id());
        assertNull(reread(entry).reportedPaidAt(), "an undone payment answers the report");

        dues.pay(session(keeper), reread(entry), DUE, null, null);
        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> dues.reportPaid(session(adult), reread(entry), true));

        var eventDues = groupEventDues();
        var date = LocalDate.of(2051, 6, 1);
        var course = oneOffOn(date, "Lehrgang");
        eventRegistrationRepo.create(course.id(), adult.id(), date, RegistrationStatus.ACCEPTED, null);
        var later = eventDues.createFor(
                stationSession(keeper, StationPermission.EVENT_EDIT),
                FinanceDuesService.DuesTarget.own(account.id()),
                new DuesPlanDraft(fees.id(), "Lehrgang 2051", 2051, 2500L, LocalDate.of(2051, 5, 1), List.of()),
                course.id(),
                date,
                LocalDate.of(2051, 4, 1));
        var notAsked = entryOf(dues.entries(session(keeper), later), adult);
        assertRefused(FinanceRefusal.DUES_NOT_ASKED_YET, () -> dues.reportPaid(session(adult), notAsked, true));
    }

    /** Payments add up to paid, only what is left can be paid, and undoing a payment opens the dues again. */
    @Test
    void paymentsAddUpAndAreUndoneThroughTheDues() {
        var plan = plan("Beitrag 2028", only(adult));
        var entry = entryOf(dues.entries(session(keeper), plan), adult);

        var first = dues.pay(session(keeper), entry, DUE, 2000L, null);
        assertEquals(DuesStatus.OPEN, reread(entry).status());
        assertRefused(FinanceRefusal.DUES_OVERPAID, () -> dues.pay(session(keeper), entry, DUE, 5000L, null));
        dues.pay(session(keeper), entry, DUE, null, null);

        var paid = reread(entry);
        assertEquals(DuesStatus.PAID, paid.status());
        assertEquals(6000L, paid.paidCents());
        assertEquals(entry.reference() + " Beitrag 2028 " + entry.memberName(), first.purpose());
        assertEquals(fees.id(), first.categoryId());
        assertEquals(adult.id(), first.memberId());
        assertTrue(published.stream()
                .anyMatch(event -> event instanceof DuesPaid duesPaid
                        && duesPaid.memberId() == adult.id()
                        && duesPaid.kind().equals("COLLECTION")));
        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> dues.pay(session(keeper), paid, DUE, 100L, null));
        assertRefused(FinanceRefusal.BOOKING_PAYS_DUES, () -> bookingService.delete(session(keeper), first));
        assertRefused(
                FinanceRefusal.BOOKING_PAYS_DUES,
                () -> bookingService.update(
                        session(keeper), first, new BookingDraft(DUE, 2000L, fees.id(), null, null, "x", "")));
        assertRefused(FinanceRefusal.DUES_HAVE_PAYMENTS, () -> dues.removeEntry(session(keeper), paid));
        assertRefused(FinanceRefusal.DUES_HAVE_PAYMENTS, () -> dues.delete(session(keeper), plan));

        dues.undoPayment(session(keeper), paid, first.id());

        var reopened = reread(entry);
        assertEquals(DuesStatus.OPEN, reopened.status());
        assertEquals(4000L, reopened.paidCents());
        assertEquals(1, dues.payments(reopened).size());
        ChangeLogAssertions.assertDeletedCopy(first, ChangeLogAssertions.actorName(session(keeper)));
    }

    /** Open dues are let go and owed again; only the account's readers and the member see them. */
    @Test
    void duesAreLetGoAndReadByTheirReadersOnly() {
        var plan = plan("Beitrag 2029", only(adult));
        var entry = entryOf(dues.entries(session(keeper), plan), adult);

        var waived = dues.waive(session(keeper), entry, "Ehrenmitglied");
        assertEquals(DuesStatus.WAIVED, waived.status());
        assertEquals("Ehrenmitglied", waived.waiveReason());
        assertFalse(dues.missing(session(keeper)).stream().anyMatch(found -> found.id() == entry.id()));
        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> dues.pay(session(keeper), waived, DUE, null, null));
        assertEquals(DuesStatus.OPEN, dues.unwaive(session(keeper), waived).status());

        assertEquals(
                entry.id(), duesGuards.requireEntry(session(adult), entry.id()).id());
        assertRefused(FinanceRefusal.DUES_ENTRY_NOT_HERE, () -> duesGuards.requireEntry(session(youth), entry.id()));
        assertRefused(FinanceRefusal.DUES_PLAN_NOT_HERE, () -> duesGuards.requirePlan(session(adult), plan.id()));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_HERE, () -> dues.waive(session(adult), entry, null));
        assertTrue(dues.plans(session(adult)).isEmpty());

        dues.removeEntry(session(keeper), entry);
        var readded = dues.addMembers(session(keeper), plan, only(adult));
        assertEquals(1, readded.size());
        dues.delete(session(keeper), plan);
        assertRefused(FinanceRefusal.DUES_PLAN_NOT_HERE, () -> duesGuards.requirePlan(session(keeper), plan.id()));
    }

    /**
     * A plan books on income only, changing its amount reaches the dues nothing was paid on, and its category stays.
     */
    @Test
    void aPlanTakesIncomeAndRepricesUnpaidDues() {
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_DIRECTION,
                () -> dues.create(
                        session(keeper),
                        account.id(),
                        new DuesPlanDraft(gear.id(), "Falsch", 2030, 100L, DUE, List.of()),
                        null));
        var plan = plan("Beitrag 2030", only(adult));

        var changed = dues.update(
                session(keeper), plan, new DuesPlanDraft(fees.id(), "Beitrag 2030", 2030, 7200L, DUE, plan.rates()));

        assertEquals(7200L, changed.amountCents());
        assertEquals(
                7200L, entryOf(dues.entries(session(keeper), changed), adult).amountCents());

        var youthFees =
                categories.create(station.id(), new CategoryDraft(null, "Jugendbeiträge", CategoryDirection.INCOME));
        dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(youthFees.id(), "Jugend 2030", 2030, 1200L, DUE, List.of()),
                only(youth));
        assertRefused(FinanceRefusal.CATEGORY_USED_BY_DUES, () -> categories.delete(youthFees));
    }

    /** Saving a plan without changing its amounts leaves every amount; a new amount skips dues set by hand. */
    @Test
    void handSetAmountsSurviveChangesOfThePlan() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2031", 2031, 6000L, DUE, List.of()),
                payers(adult, youth));
        var handSet = dues.changeAmount(session(keeper), entryOf(dues.entries(session(keeper), plan), adult), 3000L);
        assertTrue(handSet.amountSet());

        var renamed = dues.update(
                session(keeper), plan, new DuesPlanDraft(fees.id(), "Beitrag 2031 neu", 2031, 6000L, DUE, List.of()));
        assertEquals(
                3000L, entryOf(dues.entries(session(keeper), renamed), adult).amountCents());

        var raised = dues.update(
                session(keeper), plan, new DuesPlanDraft(fees.id(), "Beitrag 2031 neu", 2031, 7000L, DUE, List.of()));
        var entries = dues.entries(session(keeper), raised);
        assertEquals(3000L, entryOf(entries, adult).amountCents());
        assertEquals(7000L, entryOf(entries, youth).amountCents());
    }

    /** An amount is set on open dues only and never below what was paid; setting it to what was paid pays them. */
    @Test
    void anAmountNeverFallsBelowWhatWasPaid() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2032", 2032, 6000L, DUE, List.of()),
                payers(adult));
        var entry = entryOf(dues.entries(session(keeper), plan), adult);
        dues.pay(session(keeper), entry, DUE, 2000L, null);

        assertRefused(FinanceRefusal.DUES_BELOW_PAID, () -> dues.changeAmount(session(keeper), entry, 1000L));
        published.clear();
        var paid = dues.changeAmount(session(keeper), entry, 2000L);

        assertEquals(DuesStatus.PAID, paid.status());
        assertTrue(published.stream().anyMatch(event -> event instanceof DuesPaid));
        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> dues.changeAmount(session(keeper), paid, 4000L));
        var raised = dues.update(
                session(keeper), plan, new DuesPlanDraft(fees.id(), "Beitrag 2032", 2032, 9000L, DUE, List.of()));
        assertEquals(
                2000L, entryOf(dues.entries(session(keeper), raised), adult).amountCents());
    }

    /** Why dues were let go is read by whoever keeps the books and by the member, never by another reader. */
    @Test
    void theWaiveReasonStaysWithTheBooksAndTheMember() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2033", 2033, 6000L, DUE, List.of()),
                payers(payingReader));
        dues.waive(session(keeper), entryOf(dues.entries(session(keeper), plan), payingReader), "Ehrenmitglied");

        assertEquals(
                "Ehrenmitglied",
                entryOf(dues.entries(session(keeper), plan), payingReader).waiveReason());
        assertEquals(
                "", entryOf(dues.entries(session(reader), plan), payingReader).waiveReason());
        assertEquals(
                "Ehrenmitglied",
                entryOf(dues.entries(session(payingReader), plan), payingReader).waiveReason());
        assertTrue(dues.own(session(payingReader)).stream()
                .anyMatch(own -> own.entry().planId() == plan.id()
                        && own.entry().waiveReason().equals("Ehrenmitglied")));
    }

    /**
     * A category a plan with open dues books on is not archived. Once archived, dues opened again are still paid
     * on it.
     */
    @Test
    void aCategoryWithOpenDuesStaysOffered() {
        var spare =
                categories.create(station.id(), new CategoryDraft(null, "Förderbeiträge", CategoryDirection.INCOME));
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(spare.id(), "Förder 2034", 2034, 1000L, DUE, List.of()),
                payers(adult));

        assertRefused(FinanceRefusal.CATEGORY_USED_BY_DUES, () -> categories.setArchived(spare.id(), true));
        dues.waive(session(keeper), entryOf(dues.entries(session(keeper), plan), adult), null);
        assertTrue(categories.setArchived(spare.id(), true).archived());

        var reopened = dues.unwaive(session(keeper), entryOf(dues.entries(session(keeper), plan), adult));
        var booking = dues.pay(session(keeper), reopened, DUE, null, null);
        assertEquals(spare.id(), booking.categoryId());
    }

    /**
     * Dues offer exactly what the service lets their reader do: open dues are paid, billed, changed, let go and,
     * with nothing paid, removed by a keeper of the books; dues let go are owed again; a viewer is offered nothing.
     * Each payment is taken back by a keeper while its year is open, and not once the year is closed.
     */
    @Test
    void theActionsAreWhatTheServiceAllows() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2036", 2036, 6000L, DUE, List.of()),
                payers(adult, payingReader));
        var open = entryOf(dues.entries(session(keeper), plan), adult);
        assertEquals(
                List.of(
                        DuesEntryAction.PAY,
                        DuesEntryAction.ISSUE_INVOICE,
                        DuesEntryAction.CHANGE_AMOUNT,
                        DuesEntryAction.RELEASE,
                        DuesEntryAction.REMOVE),
                open.actions());
        assertTrue(entryOf(dues.entries(session(reader), plan), payingReader)
                .actions()
                .isEmpty());

        dues.waive(session(keeper), open, null);
        assertEquals(
                List.of(DuesEntryAction.REOPEN, DuesEntryAction.REMOVE),
                entryOf(dues.entries(session(keeper), plan), adult).actions());

        var paying = entryOf(dues.entries(session(keeper), plan), payingReader);
        dues.pay(session(keeper), paying, DUE, 1000L, null);
        var partlyPaid = entryOf(dues.entries(session(keeper), plan), payingReader);
        assertFalse(partlyPaid.actions().contains(DuesEntryAction.REMOVE));
        assertEquals(
                List.of(ClaimAction.UNDO),
                dues.payments(session(keeper), partlyPaid).getFirst().actions());
        assertTrue(
                dues.payments(session(reader), partlyPaid).getFirst().actions().isEmpty());
        var years = new FinanceYearRepository();
        assertTrue(years.close(account.id(), DUE.getYear(), null, 0));
        try {
            assertTrue(dues.payments(session(keeper), partlyPaid)
                    .getFirst()
                    .actions()
                    .isEmpty());
        } finally {
            years.reopen(account.id(), DUE.getYear(), null, "Test");
        }
    }

    /** A viewer changes nothing, not even their own dues; they still read them and their payment code. */
    @Test
    void aViewerChangesNothing() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2035", 2035, 6000L, DUE, List.of()),
                payers(payingReader));
        var own = entryOf(dues.entries(session(keeper), plan), payingReader);
        var booking = dues.pay(session(keeper), own, DUE, 1000L, null);
        var viewer = session(reader);
        var draft = new DuesPlanDraft(fees.id(), "Beitrag 2035", 2035, 6000L, DUE, List.of());

        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> dues.create(viewer, account.id(), draft, null));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> dues.update(viewer, plan, draft));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> dues.pay(viewer, own, DUE, 100L, null));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> dues.waive(viewer, own, null));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> dues.changeAmount(viewer, own, 100L));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> dues.undoPayment(viewer, own, booking.id()));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> dues.addMembers(viewer, plan, payers(adult)));
        var self = session(payingReader);
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> dues.pay(self, own, DUE, 100L, null));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> dues.waive(self, own, null));
        assertEquals(own.id(), duesGuards.requireEntry(self, own.id()).id());
    }

    /** Setting up the finances without a role on an account shows no plan, no missing dues and no entry. */
    @Test
    void aFinanceManagerWithoutARoleSeesNoDues() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2036", 2036, 6000L, DUE, List.of()),
                payers(adult));
        var entry = entryOf(dues.entries(session(keeper), plan), adult);
        var managing = stationSession(manager, StationPermission.FINANCE_MANAGER);

        assertTrue(dues.plans(managing).isEmpty());
        assertTrue(dues.missing(managing).isEmpty());
        assertRefused(FinanceRefusal.DUES_PLAN_NOT_HERE, () -> duesGuards.requirePlan(managing, plan.id()));
        assertRefused(FinanceRefusal.DUES_ENTRY_NOT_HERE, () -> duesGuards.requireEntry(managing, entry.id()));
    }

    /** Rates and payers name people of the station only, and never by a private tag. */
    @Test
    void aPlanNamesPeopleOfTheStationOnly() {
        var foreignGroup = memberGroupRepo.create(elsewhere.id(), "Fremd");
        var foreignMember = stationMemberRepo.create(
                elsewhere.id(),
                accountRepo.create("dues-foreign@test.com", "Fritz", "Fremd").id());
        var secret = userTagRepo.create(station.id(), "Geheim", null, TagVisibility.PRIVATE);

        assertRefused(
                FinanceRefusal.DUES_PEOPLE_ELSEWHERE,
                () -> dues.create(
                        session(keeper),
                        account.id(),
                        new DuesPlanDraft(
                                fees.id(),
                                "Fremd",
                                2037,
                                6000L,
                                DUE,
                                List.of(FinanceDuesRate.group(foreignGroup.id(), 100L))),
                        payers(adult)));
        assertRefused(
                FinanceRefusal.DUES_PEOPLE_ELSEWHERE,
                () -> dues.create(
                        session(keeper),
                        account.id(),
                        new DuesPlanDraft(fees.id(), "Fremd", 2037, 6000L, DUE, List.of()),
                        payers(foreignMember)));
        var byTag = new RestrictionAudience(List.of(), List.of(), List.of(secret.id()), List.of(), RestrictionMode.OR);
        assertRefused(
                MemberRefusal.TAG_PRIVATE_CHOOSES_NOBODY,
                () -> dues.create(
                        session(keeper),
                        account.id(),
                        new DuesPlanDraft(fees.id(), "Geheim", 2037, 6000L, DUE, List.of()),
                        byTag));
    }

    /** A payment is undone only through its own dues and only while its year is open. */
    @Test
    void undoingNeedsTheEntrysOwnBookingInAnOpenYear() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2026", 2026, 6000L, DUE, List.of()),
                payers(adult, youth));
        var entries = dues.entries(session(keeper), plan);
        var adultEntry = entryOf(entries, adult);
        var youthEntry = entryOf(entries, youth);
        var youthBooking = dues.pay(session(keeper), youthEntry, DUE, 1000L, null);
        var oldBooking = dues.pay(session(keeper), adultEntry, LocalDate.of(2025, 12, 1), 1000L, null);

        assertRefused(
                FinanceRefusal.BOOKING_NOT_HERE,
                () -> dues.undoPayment(session(keeper), adultEntry, youthBooking.id()));
        bookingRepo.close(account.id(), 2025, keeper.id());
        assertRefused(FinanceRefusal.YEAR_CLOSED, () -> dues.undoPayment(session(keeper), adultEntry, oldBooking.id()));
    }

    /** The payment code is the member's own, and only for dues still open. */
    @Test
    void thePaymentCodeIsForOwnOpenDuesOnly() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2038", 2038, 6000L, DUE, List.of()),
                payers(adult, youth));
        var entries = dues.entries(session(keeper), plan);
        var adultEntry = entryOf(entries, adult);
        dues.pay(session(keeper), adultEntry, DUE, null, null);

        assertRefused(FinanceRefusal.DUES_ENTRY_NOT_HERE, () -> dues.ownCode(session(youth), adultEntry, null, null));
        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> dues.ownCode(session(adult), reread(adultEntry), null, null));
    }

    /**
     * Rates by tag count like rates by group: a member matching several rates owes the lowest, one matching a single
     * rate owes it, and one matching none owes the plan's amount. A change of the rates reprices by tag as well.
     */
    @Test
    void theLowestRateOfGroupsAndTagsWins() {
        var helpers = userTagRepo.create(station.id(), "Helfer 2041");
        userTagRepo.addMember(helpers.id(), adult.id());
        userTagRepo.addMember(helpers.id(), youth.id());
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(
                        fees.id(),
                        "Staffel 2041",
                        2041,
                        6000L,
                        DUE,
                        List.of(
                                FinanceDuesRate.group(youthGroup.id(), 2400L),
                                FinanceDuesRate.tag(helpers.id(), 3000L))),
                payers(keeper, adult, youth));

        var entries = dues.entries(session(keeper), plan);
        assertEquals(3000L, entryOf(entries, adult).amountCents());
        assertEquals(2400L, entryOf(entries, youth).amountCents());
        assertEquals(6000L, entryOf(entries, keeper).amountCents());
        assertTrue(plan.rates().contains(FinanceDuesRate.tag(helpers.id(), 3000L)));

        dues.update(
                session(keeper),
                plan,
                new DuesPlanDraft(
                        fees.id(),
                        "Staffel 2041",
                        2041,
                        6000L,
                        DUE,
                        List.of(
                                FinanceDuesRate.group(youthGroup.id(), 2400L),
                                FinanceDuesRate.tag(helpers.id(), 2000L))));
        var repriced = dues.entries(session(keeper), plan);
        assertEquals(2000L, entryOf(repriced, adult).amountCents());
        assertEquals(2000L, entryOf(repriced, youth).amountCents());
        assertEquals(6000L, entryOf(repriced, keeper).amountCents());
    }

    /** A rate is for exactly one group or one tag, and a private tag is never a rate, since it would show who has it. */
    @Test
    void aRateIsForOneGroupOrOneTag() {
        var secret = userTagRepo.create(station.id(), "Geheim 2042", null, TagVisibility.PRIVATE);

        assertRefused(
                FinanceRefusal.DUES_RATE_ONE_GROUP_OR_TAG,
                () -> dues.create(
                        session(keeper),
                        account.id(),
                        new DuesPlanDraft(
                                fees.id(), "Leer", 2042, 6000L, DUE, List.of(new FinanceDuesRate(null, null, 100L))),
                        payers(adult)));
        assertRefused(
                FinanceRefusal.DUES_RATE_ONE_GROUP_OR_TAG,
                () -> dues.create(
                        session(keeper),
                        account.id(),
                        new DuesPlanDraft(
                                fees.id(),
                                "Doppelt",
                                2042,
                                6000L,
                                DUE,
                                List.of(new FinanceDuesRate(youthGroup.id(), secret.id(), 100L))),
                        payers(adult)));
        assertRefused(
                MemberRefusal.TAG_PRIVATE_CHOOSES_NOBODY,
                () -> dues.create(
                        session(keeper),
                        account.id(),
                        new DuesPlanDraft(
                                fees.id(), "Geheim", 2042, 6000L, DUE, List.of(FinanceDuesRate.tag(secret.id(), 100L))),
                        payers(adult)));
    }

    /**
     * Where a plan lets members choose, a member sets their own open dues, never below what the plan asks of them;
     * nobody sets another member's dues this way, and a plan that does not let members choose refuses it.
     */
    @Test
    void aMemberRaisesTheirOwnDuesWhereThePlanLetsThem() {
        var open = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(
                        fees.id(),
                        "Frei 2040",
                        2040,
                        6000L,
                        DUE,
                        List.of(FinanceDuesRate.group(youthGroup.id(), 2400L)),
                        true),
                payers(adult, youth));
        var fixed = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Fest 2040", 2040, 6000L, DUE, List.of()),
                payers(youth));
        var youthEntry = entryOf(dues.entries(session(keeper), open), youth);
        var own = dues.own(session(youth)).stream()
                .filter(entry -> entry.entry().id() == youthEntry.id())
                .findFirst()
                .orElseThrow();

        assertTrue(open.membersRaise());
        assertEquals(2400L, own.minimumCents());
        assertTrue(own.mayRaise());
        assertEquals(
                3000L,
                dues.setOwnAmount(session(youth), youthEntry, 3000L).entry().amountCents());
        assertRefused(FinanceRefusal.DUES_BELOW_PLAN, () -> dues.setOwnAmount(session(youth), youthEntry, 2000L));
        assertRefused(FinanceRefusal.DUES_ENTRY_NOT_HERE, () -> dues.setOwnAmount(session(adult), youthEntry, 9000L));
        var fixedEntry = entryOf(dues.entries(session(keeper), fixed), youth);
        assertRefused(
                FinanceRefusal.DUES_RAISE_NOT_OFFERED, () -> dues.setOwnAmount(session(youth), fixedEntry, 9000L));
    }

    /**
     * A member lowers their own dues again down to what the plan asks, never below what they paid; dues set to what
     * was paid are paid in full, and paid dues are no longer set at all.
     */
    @Test
    void ownDuesGoBackDownAndArePaidWhenSetToWhatWasPaid() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Frei 2041", 2041, 2000L, DUE, List.of(), true),
                payers(adult));
        var entry = entryOf(dues.entries(session(keeper), plan), adult);

        dues.setOwnAmount(session(adult), entry, 6000L);
        assertEquals(
                2000L, dues.setOwnAmount(session(adult), entry, 2000L).entry().amountCents());
        dues.setOwnAmount(session(adult), entry, 6000L);
        dues.pay(session(keeper), reread(entry), DUE, 3000L, null);
        assertRefused(FinanceRefusal.DUES_BELOW_PAID, () -> dues.setOwnAmount(session(adult), entry, 2500L));
        var paid = dues.setOwnAmount(session(adult), entry, 3000L);

        assertEquals(DuesStatus.PAID, paid.entry().status());
        assertFalse(paid.mayRaise());
        assertRefused(FinanceRefusal.DUES_NOT_OPEN, () -> dues.setOwnAmount(session(adult), entry, 4000L));
    }

    /**
     * A guardian finds the dues of the member in their care among their own, marked as the ward's, draws their
     * payment code and sets their amount on the ward's rate; somebody else reaches none of it.
     */
    @Test
    void aGuardianActsForTheDuesOfTheirWard() {
        var guardianAccount = accountRepo.create("dues-guardian@test.com", "Greta", "Guardian");
        try {
            var guardian = stationMemberRepo.create(station.id(), guardianAccount.id());
            stationMemberRepo.addManager(guardian.id(), youth.id());
            var plan = dues.create(
                    session(keeper),
                    account.id(),
                    new DuesPlanDraft(
                            fees.id(),
                            "Kinder 2043",
                            2043,
                            6000L,
                            DUE,
                            List.of(FinanceDuesRate.group(youthGroup.id(), 2400L)),
                            true),
                    payers(youth));
            var entry = entryOf(dues.entries(session(keeper), plan), youth);

            var own = ownOf(guardian, plan);
            assertTrue(own.ward());
            assertEquals(2400L, own.minimumCents());
            assertFalse(ownOf(youth, plan).ward());
            assertEquals(
                    entry.id(),
                    duesGuards.requireEntry(session(guardian), entry.id()).id());
            assertTrue(dues.ownCode(session(guardian), entry, null, null).length > 0);
            var raised = dues.setOwnAmount(session(guardian), entry, 3000L);
            assertEquals(3000L, raised.entry().amountCents());
            assertTrue(raised.ward());
            assertRefused(FinanceRefusal.DUES_BELOW_PLAN, () -> dues.setOwnAmount(session(guardian), entry, 2000L));
            assertRefused(
                    FinanceRefusal.DUES_ENTRY_NOT_HERE, () -> duesGuards.requireEntry(session(adult), entry.id()));
            assertRefused(FinanceRefusal.DUES_ENTRY_NOT_HERE, () -> dues.ownCode(session(adult), entry, null, null));
            assertRefused(FinanceRefusal.DUES_ENTRY_NOT_HERE, () -> dues.setOwnAmount(session(adult), entry, 9000L));
        } finally {
            accountRepo.delete(guardianAccount.id());
        }
    }

    /**
     * A guardian's own dues stand next to their ward's, open dues first; a ward who left the station drops out, and
     * their dues are no longer reached.
     */
    @Test
    void aGuardianListsOwnAndWardDuesUntilTheWardLeaves() {
        var guardianAccount = accountRepo.create("dues-parent@test.com", "Paula", "Parent");
        var childAccount = accountRepo.create("dues-child@test.com", "Karl", "Child");
        try {
            var guardian = stationMemberRepo.create(station.id(), guardianAccount.id());
            var child = stationMemberRepo.create(station.id(), childAccount.id());
            stationMemberRepo.addManager(guardian.id(), child.id());
            var plan = dues.create(
                    session(keeper),
                    account.id(),
                    new DuesPlanDraft(fees.id(), "Familie 2044", 2044, 3000L, DUE, List.of()),
                    payers(guardian, child));
            var entries = dues.entries(session(keeper), plan);
            var guardianEntry = entryOf(entries, guardian);
            var childEntry = entryOf(entries, child);
            dues.pay(session(keeper), guardianEntry, DUE, null, null);

            var listed = dues.own(session(guardian)).stream()
                    .filter(own -> own.entry().planId() == plan.id())
                    .toList();
            assertEquals(
                    List.of(childEntry.id(), guardianEntry.id()),
                    listed.stream().map(own -> own.entry().id()).toList());
            assertEquals(
                    List.of(true, false),
                    listed.stream().map(FinanceOwnDues::ward).toList());

            stationMemberRepo.setFormer(child.id(), true);
            assertTrue(dues.own(session(guardian)).stream()
                    .noneMatch(own -> own.entry().id() == childEntry.id()));
            assertRefused(
                    FinanceRefusal.DUES_ENTRY_NOT_HERE,
                    () -> duesGuards.requireEntry(session(guardian), childEntry.id()));
        } finally {
            accountRepo.delete(guardianAccount.id());
            accountRepo.delete(childAccount.id());
        }
    }

    /**
     * The bookkeeper sets the least a member owes, the member pays that or more, and the plan counts only the least:
     * what a member chose above it is not missing. A new amount of the plan, or one set by hand, keeps a higher
     * choice of the member and raises a lower one; once the plan no longer lets members choose, a change by hand drops
     * the choice.
     */
    @Test
    void theBookkeeperSetsTheLeastAndThePlanCountsOnlyThat() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Mindest 2045", 2045, 2000L, DUE, List.of(), true),
                payers(adult, youth, manager));
        var entries = dues.entries(session(keeper), plan);
        var adultEntry = entryOf(entries, adult);
        var youthEntry = entryOf(entries, youth);

        dues.changeAmount(session(keeper), adultEntry, 4000L);
        assertRefused(FinanceRefusal.DUES_BELOW_PLAN, () -> dues.setOwnAmount(session(adult), adultEntry, 3000L));
        var chosen = dues.setOwnAmount(session(adult), adultEntry, 5000L).entry();
        assertEquals(5000L, chosen.amountCents());
        assertEquals(4000L, chosen.minimumCents());

        var managerEntry = entryOf(entries, manager);
        dues.setOwnAmount(session(manager), managerEntry, 5000L);
        dues.setOwnAmount(session(youth), youthEntry, 3500L);
        dues.pay(session(keeper), reread(youthEntry), DUE, 2000L, null);
        var counted = dues.plans(session(keeper)).stream()
                .filter(found -> found.id() == plan.id())
                .findFirst()
                .orElseThrow();
        assertEquals(6000L, counted.missingCents());
        assertEquals(DuesStatus.OPEN, reread(youthEntry).status());

        var cheaper = dues.update(
                session(keeper),
                counted,
                new DuesPlanDraft(fees.id(), "Mindest 2045", 2045, 2500L, DUE, List.of(), true));
        assertEquals(4000L, reread(adultEntry).minimumCents());
        assertEquals(3500L, reread(youthEntry).amountCents());
        assertEquals(2000L, reread(youthEntry).minimumCents());
        assertTrue(cheaper.membersRaise());
        assertEquals(5000L, reread(managerEntry).amountCents());
        assertEquals(2500L, reread(managerEntry).minimumCents());
        var equal = dues.update(
                session(keeper),
                cheaper,
                new DuesPlanDraft(fees.id(), "Mindest 2045", 2045, 5000L, DUE, List.of(), true));
        assertEquals(5000L, reread(managerEntry).minimumCents());
        assertRefused(FinanceRefusal.DUES_BELOW_PLAN, () -> dues.setOwnAmount(session(manager), managerEntry, 4000L));
        dues.update(
                session(keeper),
                equal,
                new DuesPlanDraft(fees.id(), "Mindest 2045", 2045, 6000L, DUE, List.of(), true));
        assertEquals(6000L, reread(managerEntry).amountCents());

        dues.setOwnAmount(session(manager), managerEntry, 9000L);
        dues.changeAmount(session(keeper), reread(managerEntry), 7000L);
        assertEquals(9000L, reread(managerEntry).amountCents());
        assertEquals(7000L, reread(managerEntry).minimumCents());

        var closed = dues.update(
                session(keeper),
                dues.plans(session(keeper)).stream()
                        .filter(found -> found.id() == plan.id())
                        .findFirst()
                        .orElseThrow(),
                new DuesPlanDraft(fees.id(), "Mindest 2045", 2045, 6000L, DUE, List.of()));
        assertFalse(closed.membersRaise());
        dues.changeAmount(session(keeper), reread(managerEntry), 7000L);
        assertEquals(7000L, reread(managerEntry).amountCents());
    }

    /**
     * A fee asked for an appointment is owed by whoever is accepted on its date, and follows each member's sign-up as
     * it is stored: an automatic acceptance adds the member, a withdrawal lets unpaid dues go, accepted again they owe
     * again, paid dues stay. A person owing dues again by hand wins over later changes of others and over the
     * member's answers to other dates; a member who left the station, or one accepted while the account is archived,
     * owes nothing new. Only whoever runs appointments asks such a fee, for a date it falls on.
     */
    @Test
    void aFeeFollowsTheSignUpsOfAnAppointment() {
        var eventDues = new EventDuesService(
                dues,
                new FinanceDuesRepository(),
                eventRepo,
                eventRegistrationRepo,
                stationMemberRepo,
                occurrenceCalendar,
                new EventGroupRepository(),
                new EventGroupRegistrationRepository());
        var signUps = newEventServices(new DomainEventBus(Set.of(new EventDuesAnswerHandler(() -> eventDues))))
                .registration();
        var date = LocalDate.of(2046, 7, 10);
        var start = date.atTime(10, 0).atZone(ZoneId.of("Europe/Berlin")).toInstant();
        var camp = eventRepo.create(
                station.id(),
                "Zeltlager",
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(3600),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        eventRegistrationRepo.create(camp.id(), adult.id(), date, RegistrationStatus.ACCEPTED, null);
        var draft = new DuesPlanDraft(fees.id(), "Zeltlager 2046", 2046, 4000L, DUE, List.of());
        var runner = stationSession(keeper, StationPermission.EVENT_EDIT);

        assertRefused(
                FinanceRefusal.DUES_EVENT_NOT_RUN,
                () -> eventDues.createFor(
                        session(keeper), FinanceDuesService.DuesTarget.own(account.id()), draft, camp.id(), date));
        assertRefused(
                FinanceRefusal.DUES_EVENT_NOT_HERE,
                () -> eventDues.createFor(
                        runner, FinanceDuesService.DuesTarget.own(account.id()), draft, Integer.MAX_VALUE, date));
        assertRefused(
                FinanceRefusal.DUES_EVENT_DATE_INVALID,
                () -> eventDues.createFor(
                        runner, FinanceDuesService.DuesTarget.own(account.id()), draft, camp.id(), date.plusDays(1)));
        var plan = eventDues.createFor(runner, FinanceDuesService.DuesTarget.own(account.id()), draft, camp.id(), date);
        assertEquals(camp.id(), plan.sourceEventId());
        assertEquals(date, plan.sourceEventDate());
        assertEquals(List.of(adult.id()), memberIdsOf(dues.entries(session(keeper), plan)));
        var stranger = stationMemberRepo.create(
                elsewhere.id(),
                accountRepo.create("dues-stranger@test.com", "Sven", "Stranger").id());
        assertEquals(List.of(plan.id()), planIdsOf(dues.plansFollowing(session(keeper), camp.id(), date)));
        assertEquals(List.of(), planIdsOf(dues.plansFollowing(session(keeper), camp.id(), date.plusDays(7))));
        assertEquals(List.of(), planIdsOf(dues.plansFollowing(session(adult), camp.id(), date)));
        assertEquals(List.of(), planIdsOf(dues.plansFollowing(stationSession(stranger), camp.id(), date)));

        signUps.register(camp.id(), youth.id(), date, true, null);
        var youthEntry = entryOf(dues.entries(session(keeper), plan), youth);
        assertEquals(DuesStatus.OPEN, youthEntry.status());

        var adultSignUp = eventRegistrationRepo.findByEventAndDate(camp.id(), date).stream()
                .filter(registration -> registration.memberId() == adult.id())
                .findFirst()
                .orElseThrow();
        eventRegistrationRepo.updateStatus(adultSignUp.id(), RegistrationStatus.WITHDRAWN);
        eventDues.follow(station.id(), camp.id(), adult.id(), date);
        var adultEntry = entryOf(dues.entries(session(keeper), plan), adult);
        assertEquals(DuesStatus.WAIVED, adultEntry.status());
        assertTrue(adultEntry.unregistered());

        dues.unwaive(session(keeper), adultEntry);
        eventDues.follow(station.id(), camp.id(), youth.id(), date);
        eventDues.follow(station.id(), camp.id(), adult.id(), date.plusDays(7));
        assertEquals(
                DuesStatus.OPEN,
                entryOf(dues.entries(session(keeper), plan), adult).status());

        dues.pay(session(keeper), youthEntry, DUE, 1000L, null);
        var youthSignUp = eventRegistrationRepo.findByEventAndDate(camp.id(), date).stream()
                .filter(registration -> registration.memberId() == youth.id())
                .findFirst()
                .orElseThrow();
        eventRegistrationRepo.updateStatus(youthSignUp.id(), RegistrationStatus.WITHDRAWN);
        eventDues.follow(station.id(), camp.id(), youth.id(), date);
        assertEquals(
                DuesStatus.OPEN,
                entryOf(dues.entries(session(keeper), plan), youth).status());

        var leaverAccount = accountRepo.create("dues-leaver@test.com", "Lea", "Leaver");
        try {
            var leaver = stationMemberRepo.create(station.id(), leaverAccount.id());
            eventRegistrationRepo.create(camp.id(), leaver.id(), date, RegistrationStatus.ACCEPTED, null);
            stationMemberRepo.setFormer(leaver.id(), true);
            eventDues.follow(station.id(), camp.id(), leaver.id(), date);
            assertFalse(memberIdsOf(dues.entries(session(keeper), plan)).contains(leaver.id()));
        } finally {
            accountRepo.delete(leaverAccount.id());
        }

        var latecomerAccount = accountRepo.create("dues-latecomer@test.com", "Lars", "Latecomer");
        try {
            var latecomer = stationMemberRepo.create(station.id(), latecomerAccount.id());
            eventRegistrationRepo.create(camp.id(), latecomer.id(), date, RegistrationStatus.ACCEPTED, null);
            new FinanceAccountRepository().setArchived(account.id(), true);
            eventDues.follow(station.id(), camp.id(), latecomer.id(), date);
            assertFalse(memberIdsOf(dues.entries(session(keeper), plan)).contains(latecomer.id()));
        } finally {
            new FinanceAccountRepository().setArchived(account.id(), false);
            accountRepo.delete(latecomerAccount.id());
        }

        eventDues.moveDate(camp.id(), date, date.plusDays(7));
        assertEquals(
                date.plusDays(7),
                dues.plans(session(keeper)).stream()
                        .filter(found -> found.id() == plan.id())
                        .findFirst()
                        .orElseThrow()
                        .sourceEventDate());
    }

    /**
     * Only an accepted sign-up owes the fee: one waiting for a decision or on the waiting list owes nothing, neither
     * when the fee is asked nor when it is read again. Accepted later, the member owes it; turned down after, unpaid
     * dues are let go.
     */
    @Test
    void onlyAnAcceptedSignUpOwesTheFee() {
        var eventDues = new EventDuesService(
                dues,
                new FinanceDuesRepository(),
                eventRepo,
                eventRegistrationRepo,
                stationMemberRepo,
                occurrenceCalendar,
                new EventGroupRepository(),
                new EventGroupRegistrationRepository());
        var date = LocalDate.of(2047, 9, 18);
        var start = date.atTime(10, 0).atZone(ZoneId.of("Europe/Berlin")).toInstant();
        var trip = eventRepo.create(
                station.id(),
                "Herbstfahrt",
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(3600),
                null,
                true,
                RegistrationDeadline.none(),
                true,
                null,
                null,
                null,
                null);
        var pending = eventRegistrationRepo.create(trip.id(), adult.id(), date, RegistrationStatus.PENDING, null);
        eventRegistrationRepo.create(trip.id(), youth.id(), date, RegistrationStatus.QUEUED, null);
        var draft = new DuesPlanDraft(fees.id(), "Herbstfahrt 2047", 2047, 3000L, DUE, List.of());
        var runner = stationSession(keeper, StationPermission.EVENT_EDIT);

        var plan = eventDues.createFor(runner, FinanceDuesService.DuesTarget.own(account.id()), draft, trip.id(), date);
        assertEquals(List.of(), memberIdsOf(dues.entries(session(keeper), plan)));

        eventDues.follow(station.id(), trip.id(), adult.id(), date);
        eventDues.follow(station.id(), trip.id(), youth.id(), date);
        assertEquals(List.of(), memberIdsOf(dues.entries(session(keeper), plan)));

        eventRegistrationRepo.updateStatus(pending.id(), RegistrationStatus.ACCEPTED);
        eventDues.follow(station.id(), trip.id(), adult.id(), date);
        assertEquals(List.of(adult.id()), memberIdsOf(dues.entries(session(keeper), plan)));
        assertEquals(
                DuesStatus.OPEN,
                entryOf(dues.entries(session(keeper), plan), adult).status());

        eventRegistrationRepo.updateStatus(pending.id(), RegistrationStatus.DENIED);
        eventDues.follow(station.id(), trip.id(), adult.id(), date);
        var denied = entryOf(dues.entries(session(keeper), plan), adult);
        assertEquals(DuesStatus.WAIVED, denied.status());
        assertTrue(denied.unregistered());
    }

    /**
     * Whoever handles the sign-ups turns a member down and keeps their fee owed: the fee the denial let go is owed
     * again, and keeping it twice changes nothing. A member who withdrew themselves owes nothing more.
     */
    @Test
    void theOrganisersKeepTheFeeOfASignUpTheyTurnedDownOwed() {
        var eventDues = new EventDuesService(
                dues,
                new FinanceDuesRepository(),
                eventRepo,
                eventRegistrationRepo,
                stationMemberRepo,
                occurrenceCalendar,
                new EventGroupRepository(),
                new EventGroupRegistrationRepository());
        var date = LocalDate.of(2048, 5, 20);
        var start = date.atTime(10, 0).atZone(ZoneId.of("Europe/Berlin")).toInstant();
        var course = eventRepo.create(
                station.id(),
                "Lehrgang",
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(3600),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        var signUp = eventRegistrationRepo.create(course.id(), adult.id(), date, RegistrationStatus.ACCEPTED, null);
        var runner = stationSession(keeper, StationPermission.EVENT_EDIT);
        var plan = eventDues.createFor(
                runner,
                FinanceDuesService.DuesTarget.own(account.id()),
                new DuesPlanDraft(fees.id(), "Lehrgang 2048", 2048, 2500L, DUE, List.of()),
                course.id(),
                date);

        eventRegistrationRepo.updateStatus(signUp.id(), RegistrationStatus.WITHDRAWN);
        eventDues.follow(station.id(), course.id(), adult.id(), date);
        assertEquals(
                DuesStatus.WAIVED,
                entryOf(dues.entries(session(keeper), plan), adult).status());
        assertRefused(
                FinanceRefusal.FEE_KEPT_ONLY_AFTER_DENIAL,
                () -> eventDues.keepAfterSignOff(runner, course.id(), adult.id(), date));

        eventRegistrationRepo.updateStatus(signUp.id(), RegistrationStatus.DENIED);
        eventDues.follow(station.id(), course.id(), adult.id(), date);
        eventDues.keepAfterSignOff(runner, course.id(), adult.id(), date);
        var kept = entryOf(dues.entries(session(keeper), plan), adult);
        assertEquals(DuesStatus.OPEN, kept.status());
        assertFalse(kept.unregistered());

        eventDues.keepAfterSignOff(runner, course.id(), adult.id(), date);
        assertEquals(
                DuesStatus.OPEN,
                entryOf(dues.entries(session(keeper), plan), adult).status());
    }

    /**
     * An event group's fee follows the group sign-up, whichever appointments a member chose: a member accepted for the
     * group owes it even without the first appointment, one still waiting owes it once accepted, and a withdrawal lets
     * it go. A fee of a single appointment of the group is owed only by those accepted on that appointment. The
     * organisers see the group fee per accepted group sign-up, and on each appointment beside its own fee.
     */
    @Test
    void aGroupFeeFollowsTheGroupSignUpWhicheverAppointmentsAreChosen() {
        var eventDues = groupEventDues();
        var camp = campWithTwoDays(LocalDate.of(2049, 7, 10));
        var groupSignUps = new EventGroupRegistrationRepository();
        groupSignUps.signUp(camp.groupId(), adult.id(), RegistrationStatus.ACCEPTED, null);
        groupSignUps.signUp(camp.groupId(), youth.id(), RegistrationStatus.PENDING, null);
        eventRegistrationRepo.create(
                camp.secondDay(), adult.id(), camp.secondDate(), RegistrationStatus.ACCEPTED, null);
        eventRegistrationRepo.create(camp.firstDay(), youth.id(), camp.firstDate(), RegistrationStatus.PENDING, null);
        var runner = stationSession(keeper, StationPermission.EVENT_EDIT);

        var groupFee = eventDues.createForGroup(
                runner,
                FinanceDuesService.DuesTarget.own(account.id()),
                new DuesPlanDraft(fees.id(), "Zeltlager 2049", 2049, 9500L, DUE, List.of()),
                camp.groupId(),
                null);
        assertEquals(camp.groupId(), groupFee.sourceGroupId());
        assertNull(groupFee.sourceEventId());
        assertTrue(groupFee.followsSignUps());
        assertEquals(
                List.of(adult.id()),
                dues.entries(session(keeper), groupFee).stream()
                        .map(FinanceDuesEntry::memberId)
                        .toList(),
                "accepted for the group without the first appointment");
        assertEquals(
                List.of(groupFee.id()),
                dues.plansFollowingGroup(session(keeper), camp.groupId()).stream()
                        .map(FinanceDuesPlan::id)
                        .toList());
        assertEquals(
                List.of(groupFee.id()),
                planIdsOf(dues.plansFollowingWithGroup(session(keeper), camp.firstDay(), camp.firstDate())),
                "a checklist of a part may follow the group's fee");
        assertEquals(List.of(), planIdsOf(dues.plansFollowing(session(keeper), camp.firstDay(), camp.firstDate())));

        groupSignUps.signUp(camp.groupId(), youth.id(), RegistrationStatus.ACCEPTED, null);
        eventDues.followGroup(station.id(), camp.groupId(), youth.id());
        assertEquals(
                DuesStatus.OPEN,
                entryOf(dues.entries(session(keeper), groupFee), youth).status());

        var food = eventDues.createFor(
                runner,
                FinanceDuesService.DuesTarget.own(account.id()),
                new DuesPlanDraft(fees.id(), "Verpflegung Tag 1", 2049, 1500L, DUE, List.of()),
                camp.firstDay(),
                camp.firstDate());
        assertEquals(List.of(), dues.entries(session(keeper), food), "nobody is accepted on the first day yet");
        var youthOnFirstDay = eventRegistrationRepo
                .findOne(camp.firstDay(), youth.id(), camp.firstDate())
                .orElseThrow();
        eventRegistrationRepo.updateStatus(youthOnFirstDay.id(), RegistrationStatus.ACCEPTED);
        eventDues.follow(station.id(), camp.firstDay(), youth.id(), camp.firstDate());
        assertEquals(
                List.of(youth.id()),
                dues.entries(session(keeper), food).stream()
                        .map(FinanceDuesEntry::memberId)
                        .toList(),
                "a single day's fee only for those accepted on it");

        assertEquals(
                Map.of(adult.id(), SignUpPaymentState.OPEN, youth.id(), SignUpPaymentState.OPEN),
                statesOf(eventDues.groupPaymentsOf(station.id(), camp.groupId())));
        assertEquals(
                Map.of(adult.id(), SignUpPaymentState.OPEN),
                statesOf(eventDues.paymentsOf(station.id(), camp.secondDay(), camp.secondDate())),
                "the second day shows the group fee of whoever is accepted there");

        groupSignUps.signUp(camp.groupId(), adult.id(), RegistrationStatus.WITHDRAWN, null);
        eventDues.followGroup(station.id(), camp.groupId(), adult.id());
        var released = entryOf(dues.entries(session(keeper), groupFee), adult);
        assertEquals(DuesStatus.WAIVED, released.status());
        assertTrue(released.unregistered());
        assertEquals(
                Map.of(youth.id(), SignUpPaymentState.OPEN),
                statesOf(eventDues.groupPaymentsOf(station.id(), camp.groupId())));
    }

    /**
     * Whoever handles an event group's sign-ups turns a member down and keeps the group fee owed, also for a member who
     * chose none of the appointments the request could name. A member who withdrew themselves owes nothing more. A
     * group fee is asked only by someone who edits appointments, and only of a group of their own station.
     */
    @Test
    void theOrganisersKeepTheGroupFeeOfAGroupSignUpTheyTurnedDownOwed() {
        var eventDues = groupEventDues();
        var camp = campWithTwoDays(LocalDate.of(2050, 7, 10));
        var groupSignUps = new EventGroupRegistrationRepository();
        groupSignUps.signUp(camp.groupId(), adult.id(), RegistrationStatus.ACCEPTED, null);
        groupSignUps.signUp(camp.groupId(), youth.id(), RegistrationStatus.ACCEPTED, null);
        var runner = stationSession(keeper, StationPermission.EVENT_EDIT);
        var draft = new DuesPlanDraft(fees.id(), "Zeltlager 2050", 2050, 9500L, DUE, List.of());
        assertRefused(
                FinanceRefusal.DUES_EVENT_NOT_RUN,
                () -> eventDues.createForGroup(
                        session(keeper), FinanceDuesService.DuesTarget.own(account.id()), draft, camp.groupId(), null));
        var foreign = new EventGroupRepository()
                .create(elsewhere.id(), new EventGroupDetails("Fremdes Lager", null, null, null, false, null));
        assertRefused(
                FinanceRefusal.DUES_EVENT_NOT_HERE,
                () -> eventDues.createForGroup(
                        runner, FinanceDuesService.DuesTarget.own(account.id()), draft, foreign.id(), null));
        var groupFee = eventDues.createForGroup(
                runner, FinanceDuesService.DuesTarget.own(account.id()), draft, camp.groupId(), null);

        groupSignUps.signUp(camp.groupId(), adult.id(), RegistrationStatus.DENIED, null);
        eventDues.followGroup(station.id(), camp.groupId(), adult.id());
        assertEquals(
                DuesStatus.WAIVED,
                entryOf(dues.entries(session(keeper), groupFee), adult).status());
        eventDues.keepGroupAfterSignOff(runner, camp.groupId(), adult.id());
        var kept = entryOf(dues.entries(session(keeper), groupFee), adult);
        assertEquals(DuesStatus.OPEN, kept.status());
        assertFalse(kept.unregistered());

        groupSignUps.signUp(camp.groupId(), youth.id(), RegistrationStatus.WITHDRAWN, null);
        eventDues.followGroup(station.id(), camp.groupId(), youth.id());
        assertRefused(
                FinanceRefusal.FEE_KEPT_ONLY_AFTER_DENIAL,
                () -> eventDues.keepGroupAfterSignOff(runner, camp.groupId(), youth.id()));
        assertEquals(
                DuesStatus.WAIVED,
                entryOf(dues.entries(session(keeper), groupFee), youth).status());
    }

    private EventDuesService groupEventDues() {
        return new EventDuesService(
                dues,
                new FinanceDuesRepository(),
                eventRepo,
                eventRegistrationRepo,
                stationMemberRepo,
                occurrenceCalendar,
                new EventGroupRepository(),
                new EventGroupRegistrationRepository());
    }

    /**
     * An event group of the station with two one-off appointments on consecutive days, both optional.
     *
     * @param firstDate the day of the first appointment
     */
    private Camp campWithTwoDays(LocalDate firstDate) {
        var groups = new EventGroupRepository();
        var group = groups.create(station.id(), new EventGroupDetails("Zeltlager", null, null, null, false, null));
        var set = groups.createSet(group.id(), "Tage", 0, 0);
        var first = oneOffOn(firstDate, "Tag 1");
        var second = oneOffOn(firstDate.plusDays(1), "Tag 2");
        groups.claimPart(first.id(), set.id());
        groups.claimPart(second.id(), set.id());
        return new Camp(group.id(), first.id(), firstDate, second.id(), firstDate.plusDays(1));
    }

    private StationEvent oneOffOn(LocalDate date, String name) {
        var start = date.atTime(10, 0).atZone(ZoneId.of("Europe/Berlin")).toInstant();
        return eventRepo.create(
                station.id(),
                name,
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(3600),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    private static Map<Integer, SignUpPaymentState> statesOf(List<SignUpPayment> payments) {
        var states = new HashMap<Integer, SignUpPaymentState>();
        for (var payment : payments) states.put(payment.memberId(), payment.state());
        return states;
    }

    /**
     * An event group with two appointments on consecutive days.
     *
     * @param groupId    the event group
     * @param firstDay   the first appointment
     * @param firstDate  its day
     * @param secondDay  the second appointment
     * @param secondDate its day
     */
    private record Camp(int groupId, int firstDay, LocalDate firstDate, int secondDay, LocalDate secondDate) {}

    /**
     * A fee asked from a day on shows before it without the way to pay it: no bank details or purpose, no payment code,
     * no notice that it is owed, and the sign-up shows it as not asked rather than open. Once the day has come its
     * payers are told once, and it is paid as any fee. A day after the due date is refused.
     */
    @Test
    void aFeeAskedFromADayOnShowsWithoutTheWayToPayUntilThen() {
        var eventDues = new EventDuesService(
                dues,
                new FinanceDuesRepository(),
                eventRepo,
                eventRegistrationRepo,
                stationMemberRepo,
                occurrenceCalendar,
                new EventGroupRepository(),
                new EventGroupRegistrationRepository());
        var date = LocalDate.of(2049, 6, 10);
        var start = date.atTime(10, 0).atZone(ZoneId.of("Europe/Berlin")).toInstant();
        var camp = eventRepo.create(
                station.id(),
                "Sommerlager",
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(3600),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        eventRegistrationRepo.create(camp.id(), adult.id(), date, RegistrationStatus.ACCEPTED, null);
        var runner = stationSession(keeper, StationPermission.EVENT_EDIT);
        var later = LocalDate.now(ZoneOffset.UTC).plusDays(30);
        var draft = new DuesPlanDraft(fees.id(), "Sommerlager 2049", 2049, 9000L, later.plusDays(14), List.of());
        var target = FinanceDuesService.DuesTarget.own(account.id());

        assertRefused(
                FinanceRefusal.DUES_REQUESTED_AFTER_DUE,
                () -> eventDues.createFor(runner, target, draft, camp.id(), date, later.plusDays(15)));
        published.clear();
        var plan = eventDues.createFor(runner, target, draft, camp.id(), date, later);

        assertEquals(later, plan.requestedFrom());
        assertTrue(published.stream().noneMatch(event -> event instanceof DuesOwed));
        var own = dues.own(session(adult)).stream()
                .filter(each -> each.entry().planId() == plan.id())
                .findFirst()
                .orElseThrow();
        assertNull(own.iban());
        assertEquals("", own.purpose());
        assertRefused(FinanceRefusal.DUES_NOT_ASKED_YET, () -> dues.ownCode(session(adult), own.entry(), null, null));
        assertEquals(
                List.of(new SignUpPayment(adult.id(), SignUpPaymentState.NOT_ASKED)),
                eventDues.paymentsOf(station.id(), camp.id(), date));

        new FinanceDuesRepository()
                .setRequestedFrom(plan.id(), LocalDate.now(ZoneOffset.UTC).minusDays(1));
        var modules = mock(ModuleAvailability.class);
        when(modules.isOn(anyInt(), any())).thenReturn(true);
        var requests = new FinanceFeeRequests(new FinanceDuesRepository(), dues, stationRepo, modules);
        published.clear();

        assertTrue(requests.sweep(Instant.now()) >= 1);
        assertTrue(published.stream().anyMatch(event -> event instanceof DuesOwed owed && owed.planId() == plan.id()));
        published.clear();
        requests.sweep(Instant.now());
        assertTrue(published.stream().noneMatch(event -> event instanceof DuesOwed owed && owed.planId() == plan.id()));
        var asked = entryOf(dues.entries(session(keeper), plan), adult);
        assertTrue(dues.ownCode(session(adult), asked, null, null).length > 0);
    }

    /**
     * The day a fee is asked from moves only while it is not asked: cleared, the fee is asked and its payers notified
     * at once; asked, a later day is refused. The notice waits for a station whose finances are off and for a station
     * whose day has not come although UTC's next day has.
     */
    @Test
    void theDayAFeeIsAskedFromMovesOnlyWhileItIsNotAsked() {
        var eventDues = new EventDuesService(
                dues,
                new FinanceDuesRepository(),
                eventRepo,
                eventRegistrationRepo,
                stationMemberRepo,
                occurrenceCalendar,
                new EventGroupRepository(),
                new EventGroupRegistrationRepository());
        var date = LocalDate.of(2050, 6, 10);
        var start = date.atTime(10, 0).atZone(ZoneId.of("Europe/Berlin")).toInstant();
        var trip = eventRepo.create(
                station.id(),
                "Herbstlager",
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(3600),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        eventRegistrationRepo.create(trip.id(), adult.id(), date, RegistrationStatus.ACCEPTED, null);
        var runner = stationSession(keeper, StationPermission.EVENT_EDIT);
        var today = LocalDate.now(ZoneOffset.UTC);
        var draft = new DuesPlanDraft(fees.id(), "Herbstlager 2050", 2050, 7000L, today.plusDays(60), List.of());
        var plan = eventDues.createFor(
                runner, FinanceDuesService.DuesTarget.own(account.id()), draft, trip.id(), date, today.plusDays(1));

        var modules = mock(ModuleAvailability.class);
        when(modules.isOn(anyInt(), any())).thenReturn(false);
        published.clear();
        new FinanceFeeRequests(new FinanceDuesRepository(), dues, stationRepo, modules)
                .sweep(today.atTime(23, 30).toInstant(ZoneOffset.UTC));
        assertTrue(published.stream().noneMatch(event -> event instanceof DuesOwed));
        when(modules.isOn(anyInt(), any())).thenReturn(true);
        new FinanceFeeRequests(new FinanceDuesRepository(), dues, stationRepo, modules)
                .sweep(today.atTime(12, 0).toInstant(ZoneOffset.UTC));
        assertTrue(published.stream().noneMatch(event -> event instanceof DuesOwed));

        var cleared = dues.update(session(keeper), plan, draft, null);
        assertTrue(published.stream().anyMatch(event -> event instanceof DuesOwed owed && owed.planId() == plan.id()));
        assertTrue(
                dues.ownCode(session(adult), entryOf(dues.entries(session(keeper), cleared), adult), null, null).length
                        > 0);

        assertRefused(
                FinanceRefusal.DUES_ALREADY_ASKED,
                () -> dues.update(session(keeper), cleared, draft, today.plusDays(5)));
        assertRefused(
                FinanceRefusal.DUES_REQUESTED_AFTER_DUE,
                () -> dues.update(session(keeper), cleared, draft, today.plusDays(61)));
    }

    /**
     * A checklist column tied to a payment request is ticked for a member whose dues are paid in the sense of their
     * status: a part payment, dues let go and dues raised above what was paid tick nothing. Untying it
     * brings the hand-written ticks back.
     */
    @Test
    void aTiedChecklistColumnFollowsThePayments() {
        var checklists = new ChecklistService(
                checklistRepo,
                stationMemberRepo,
                memberGroupRepo,
                userTagRepo,
                eventRegistrationRepo,
                privateTags,
                new FinanceDuesRepository());
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Liste 2047", 2047, 2000L, DUE, List.of()),
                payers(adult, youth, reader, payingReader));
        var list = checklistRepo.create(station.id(), "Lager", "", RestrictionMode.OR, keeper.id(), null, null);
        var adultRow = checklistRepo.createEntry(list.id(), adult.id());
        var youthRow = checklistRepo.createEntry(list.id(), youth.id());
        var readerRow = checklistRepo.createEntry(list.id(), reader.id());
        var waivedRow = checklistRepo.createEntry(list.id(), payingReader.id());
        var column = checklists.addColumn(list.id(), "Bezahlt", "", null);
        checklists.writeCell(youthRow.id(), column.id(), true, null, keeper.id());
        var entries = dues.entries(session(keeper), plan);
        dues.pay(session(keeper), entryOf(entries, adult), DUE, null, null);
        dues.pay(session(keeper), entryOf(entries, youth), DUE, 1000L, null);
        dues.changeAmount(session(keeper), entryOf(entries, reader), 3000L);
        dues.pay(session(keeper), entryOf(dues.entries(session(keeper), plan), reader), DUE, 2000L, null);
        dues.waive(session(keeper), entryOf(entries, payingReader), "Ehrenmitglied");

        var tied = checklists.tieColumn(column, plan.id());
        var tiedTicks = ticksOf(checklists, list.id(), tied.id());
        checklists.tieColumn(tied, null);
        var handTicks = ticksOf(checklists, list.id(), tied.id());

        assertEquals(plan.id(), tied.duesPlanId());
        assertEquals(Set.of(adultRow.id()), tiedTicks);
        assertEquals(Set.of(youthRow.id()), handTicks);
        assertFalse(tiedTicks.contains(readerRow.id()) || tiedTicks.contains(waivedRow.id()));
    }

    /**
     * Whoever handles the registrations of an appointment date sees per sign-up whether its fee is paid, partly paid,
     * open or let go, without amounts; an appointment of another station is not there.
     */
    @Test
    void organisersSeeWhetherEachSignUpPaid() {
        var eventDues = new EventDuesService(
                dues,
                new FinanceDuesRepository(),
                eventRepo,
                eventRegistrationRepo,
                stationMemberRepo,
                occurrenceCalendar,
                new EventGroupRepository(),
                new EventGroupRegistrationRepository());
        var date = LocalDate.of(2047, 8, 14);
        var course = oneTimeEvent("Lehrgang", date);
        var withdrawn = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create("dues-organiser-withdrawn@test.com", "Wanda", "Withdrawn")
                        .id());
        var released = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create("dues-organiser-released@test.com", "Rita", "Released")
                        .id());
        for (var member : List.of(adult, youth, reader, payingReader, withdrawn, released)) {
            eventRegistrationRepo.create(course.id(), member.id(), date, RegistrationStatus.ACCEPTED, null);
        }
        var plan = eventDues.createFor(
                stationSession(keeper, StationPermission.EVENT_EDIT),
                FinanceDuesService.DuesTarget.own(account.id()),
                new DuesPlanDraft(fees.id(), "Lehrgang 2047", 2047, 3000L, DUE, List.of()),
                course.id(),
                date);
        var entries = dues.entries(session(keeper), plan);
        dues.pay(session(keeper), entryOf(entries, adult), DUE, null, null);
        dues.pay(session(keeper), entryOf(entries, youth), DUE, 1000L, null);
        dues.waive(session(keeper), entryOf(entries, reader), "Ausbilder");
        dues.pay(session(keeper), entryOf(entries, withdrawn), DUE, 1000L, null);
        dues.pay(session(keeper), entryOf(entries, released), DUE, null, null);
        var withdrawnSignUp = eventRegistrationRepo.findByEventAndDate(course.id(), date).stream()
                .filter(registration -> registration.memberId() == withdrawn.id())
                .findFirst()
                .orElseThrow();
        eventRegistrationRepo.updateStatus(withdrawnSignUp.id(), RegistrationStatus.WITHDRAWN);
        stationMemberRepo.setFormer(released.id(), true);

        var states = new HashMap<Integer, SignUpPaymentState>();
        eventDues
                .paymentsOf(station.id(), course.id(), date)
                .forEach(each -> states.put(each.memberId(), each.state()));

        assertEquals(
                Map.of(
                        adult.id(), SignUpPaymentState.PAID,
                        youth.id(), SignUpPaymentState.PARTLY_PAID,
                        reader.id(), SignUpPaymentState.WAIVED,
                        payingReader.id(), SignUpPaymentState.OPEN),
                states);
        assertEquals(List.of(), eventDues.paymentsOf(station.id(), course.id(), date.plusDays(1)));
        assertRefused(
                FinanceRefusal.DUES_EVENT_NOT_HERE, () -> eventDues.paymentsOf(elsewhere.id(), course.id(), date));
    }

    /**
     * A checklist pointed at another date of an appointment loses the fee ties of its columns, which then show that
     * they no longer follow a fee; kept on its date it keeps them, and tying or untying a column by hand drops the mark.
     */
    @Test
    void aChecklistMovedToAnotherDateLosesItsFeeTies() {
        var checklists = new ChecklistService(
                checklistRepo,
                stationMemberRepo,
                memberGroupRepo,
                userTagRepo,
                eventRegistrationRepo,
                privateTags,
                new FinanceDuesRepository());
        var date = LocalDate.of(2048, 5, 2);
        var drill = oneTimeEvent("Übung", date);
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Übung 2048", 2048, 500L, DUE, List.of()),
                payers(adult));
        var list = checklistRepo.create(station.id(), "Übung", "", RestrictionMode.OR, keeper.id(), drill.id(), date);
        var column = checklists.tieColumn(checklists.addColumn(list.id(), "Bezahlt", "", null), plan.id());

        checklists.followOccurrence(list.id(), new ChecklistService.OccurrenceSpec(drill.id(), date));
        assertEquals(plan.id(), checklists.findColumn(column.id()).orElseThrow().duesPlanId());

        checklists.followOccurrence(list.id(), new ChecklistService.OccurrenceSpec(drill.id(), date.plusDays(7)));
        var moved = checklists.findColumn(column.id()).orElseThrow();
        assertNull(moved.duesPlanId());
        assertTrue(moved.feeTieCleared());

        assertFalse(checklists.tieColumn(moved, null).feeTieCleared());

        var retied = checklists.tieColumn(moved, plan.id());
        checklists.update(list.id(), "Übung", "", RestrictionMode.OR, ChecklistService.FilterSpec.empty());
        var filtered = checklists.findColumn(retied.id()).orElseThrow();
        assertNull(filtered.duesPlanId());
        assertTrue(filtered.feeTieCleared());
    }

    /**
     * A checklist following a one-off appointment moves along with it to its new day and keeps its fee ties; one
     * following another date of the appointment stays where it is.
     */
    @Test
    void aChecklistMovesAlongWithItsAppointment() {
        var checklists = new ChecklistService(
                checklistRepo,
                stationMemberRepo,
                memberGroupRepo,
                userTagRepo,
                eventRegistrationRepo,
                privateTags,
                new FinanceDuesRepository());
        var date = LocalDate.of(2048, 6, 6);
        var drill = oneTimeEvent("Übung verschoben", date);
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Übung verschoben 2048", 2048, 500L, DUE, List.of()),
                payers(adult));
        var list = checklistRepo.create(
                station.id(), "Übung verschoben", "", RestrictionMode.OR, keeper.id(), drill.id(), date);
        var column = checklists.tieColumn(checklists.addColumn(list.id(), "Bezahlt", "", null), plan.id());
        var other = checklistRepo.create(
                station.id(), "Übung später", "", RestrictionMode.OR, keeper.id(), drill.id(), date.plusDays(14));

        checklists.moveDate(drill.id(), date, date.plusDays(3));

        assertEquals(
                date.plusDays(3),
                checklistRepo.findById(list.id()).orElseThrow().sourceEventDate());
        var kept = checklists.findColumn(column.id()).orElseThrow();
        assertEquals(plan.id(), kept.duesPlanId());
        assertFalse(kept.feeTieCleared());
        assertEquals(
                date.plusDays(14),
                checklistRepo.findById(other.id()).orElseThrow().sourceEventDate());
    }

    private StationEvent oneTimeEvent(String name, LocalDate date) {
        var start = date.atTime(10, 0).atZone(ZoneId.of("Europe/Berlin")).toInstant();
        return eventRepo.create(
                station.id(),
                name,
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(3600),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    private static Set<Integer> ticksOf(ChecklistService checklists, int listId, int columnId) {
        return checklists.findCells(listId).stream()
                .filter(cell -> cell.columnId() == columnId && cell.checked())
                .map(ChecklistCell::entryId)
                .collect(Collectors.toSet());
    }

    /**
     * A plan on an account is paid into the fund it names, its first fund when it names none, and its payments are
     * booked there, also once the fund was archived; a new plan on an archived fund, and naming a fund of another
     * account, are refused.
     */
    @Test
    void aPlanIsPaidIntoItsFund() {
        var split = setup.createAccount(
                        station.id(),
                        new AccountDraft(holderId, "Geteilt", AccountKind.BANK, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var funds = new FinanceFundRepository();
        var first = funds.findByAccount(split.id()).getFirst();
        var youthFund = funds.create(split.id(), holderId, "Jugend", 0);

        var forYouth = dues.create(
                session(keeper),
                split.id(),
                new DuesPlanDraft(fees.id(), "Jugend 2048", 2048, 1500L, DUE, List.of(), false, youthFund.id()),
                payers(adult));
        var forFirst = dues.create(
                session(keeper),
                split.id(),
                new DuesPlanDraft(fees.id(), "Verein 2048", 2048, 1500L, DUE, List.of()),
                payers(adult));
        funds.setArchived(youthFund.id(), true);
        var booking =
                dues.pay(session(keeper), entryOf(dues.entries(session(keeper), forYouth), adult), DUE, null, null);

        assertRefused(
                FinanceRefusal.FUND_ARCHIVED,
                () -> dues.create(
                        session(keeper),
                        split.id(),
                        new DuesPlanDraft(fees.id(), "Archiv", 2048, 1500L, DUE, List.of(), false, youthFund.id()),
                        payers(adult)));
        assertEquals(youthFund.id(), forYouth.fundId());
        assertEquals(first.id(), forFirst.fundId());
        assertEquals(youthFund.id(), booking.fundId());
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> dues.create(
                        session(keeper),
                        account.id(),
                        new DuesPlanDraft(fees.id(), "Falsch", 2048, 1500L, DUE, List.of(), false, youthFund.id()),
                        payers(adult)));
    }

    /** A plan on an account with one fund lands in that fund, and adding another fund leaves it there. */
    @Test
    void aPlanStaysInTheFirstFundWhenAnotherIsAdded() {
        var later = setup.createAccount(
                        station.id(),
                        new AccountDraft(holderId, "Später geteilt", AccountKind.BANK, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var before = dues.create(
                session(keeper),
                later.id(),
                new DuesPlanDraft(fees.id(), "Vorher 2049", 2049, 1000L, DUE, List.of()),
                payers(adult));
        var funds = new FinanceFundRepository();
        var first = funds.findByAccount(later.id()).getFirst();
        assertEquals(first.id(), before.fundId());
        funds.create(later.id(), holderId, "Jugend", 0);

        assertEquals(
                first.id(), duesGuards.requirePlan(session(keeper), before.id()).fundId());
    }

    /**
     * Whoever keeps the books of one fund only reads, sets up and is paid the dues of that fund, and reaches nothing
     * of another fund of the same account.
     */
    @Test
    void aFundsPeopleKeepTheDuesOfTheirFund() {
        var split = setup.createAccount(
                        station.id(),
                        new AccountDraft(holderId, "Geteilt Leute", AccountKind.BANK, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var funds = new FinanceFundRepository();
        var first = funds.findByAccount(split.id()).getFirst();
        var youthFund = funds.create(split.id(), holderId, "Jugend", 0);
        var fundKeeper = stationMemberRepo.create(
                station.id(),
                accountRepo.create("dues-fund@test.com", "Fiona", "Fund").id());
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, youthFund.id(), only(fundKeeper));
        var ours = dues.create(
                session(keeper),
                split.id(),
                new DuesPlanDraft(fees.id(), "Jugend 2049", 2049, 1000L, DUE, List.of(), false, youthFund.id()),
                payers(adult));
        var theirs = dues.create(
                session(keeper),
                split.id(),
                new DuesPlanDraft(fees.id(), "Verein 2049", 2049, 1000L, DUE, List.of(), false, first.id()),
                payers(adult));

        var seen = dues.plans(session(fundKeeper)).stream()
                .map(FinanceDuesPlan::id)
                .toList();
        var booking =
                dues.pay(session(fundKeeper), entryOf(dues.entries(session(fundKeeper), ours), adult), DUE, null, null);
        var own = dues.create(
                session(fundKeeper),
                split.id(),
                new DuesPlanDraft(fees.id(), "Zeltlager 2049", 2049, 500L, DUE, List.of(), false, youthFund.id()),
                payers(adult));

        assertTrue(seen.contains(ours.id()));
        assertFalse(seen.contains(theirs.id()));
        assertEquals(youthFund.id(), booking.fundId());
        assertEquals(youthFund.id(), own.fundId());
        assertRefused(
                FinanceRefusal.DUES_PLAN_NOT_HERE, () -> duesGuards.requirePlan(session(fundKeeper), theirs.id()));
        var theirEntry = entryOf(dues.entries(session(keeper), theirs), adult);
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE, () -> dues.pay(session(fundKeeper), theirEntry, DUE, null, null));
        var fundViewer = stationMemberRepo.create(
                station.id(),
                accountRepo.create("dues-fund-viewer@test.com", "Vera", "Fund").id());
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_VIEWERS, youthFund.id(), only(fundViewer));
        assertEquals(
                ours.id(),
                duesGuards.requirePlan(session(fundViewer), ours.id()).id());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> dues.waive(session(fundViewer), entryOf(dues.entries(session(fundViewer), ours), adult), null));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> dues.create(
                        session(fundKeeper),
                        split.id(),
                        new DuesPlanDraft(fees.id(), "Fremd 2049", 2049, 500L, DUE, List.of(), false, first.id()),
                        payers(adult)));
    }

    /** Changing a plan turns members setting their own dues on and off; a change that leaves it out turns it off. */
    @Test
    void aChangeOfThePlanTurnsOwnDuesOnAndOff() {
        var plan = dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Wechsel 2042", 2042, 2000L, DUE, List.of()),
                payers(adult));
        var fixedOwn = ownOf(adult, plan);
        assertFalse(fixedOwn.mayRaise());

        var opened = dues.update(
                session(keeper), plan, new DuesPlanDraft(fees.id(), "Wechsel 2042", 2042, 2000L, DUE, List.of(), true));
        assertTrue(opened.membersRaise());
        assertTrue(ownOf(adult, plan).mayRaise());

        var closed = dues.update(
                session(keeper), opened, new DuesPlanDraft(fees.id(), "Wechsel 2042", 2042, 2000L, DUE, List.of()));
        assertFalse(closed.membersRaise());
        assertFalse(ownOf(adult, plan).mayRaise());
    }

    /** An account with a dues plan keeps its records and is archived rather than removed. */
    @Test
    void anAccountWithAPlanKeepsItsRecords() {
        var spare = setup.createAccount(
                        station.id(),
                        new AccountDraft(holderId, "Sparkonto", AccountKind.BANK, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        dues.create(
                session(keeper),
                spare.id(),
                new DuesPlanDraft(fees.id(), "Spar 2039", 2039, 1000L, DUE, List.of()),
                payers(adult));

        assertRefused(FinanceRefusal.ACCOUNT_HAS_RECORDS, () -> setup.deleteAccount(spare.id(), SYSTEM_ACTOR));
    }

    private static RestrictionAudience payers(StationMember... members) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                Arrays.stream(members).map(StationMember::id).toList(),
                RestrictionMode.OR);
    }

    private static FinanceDuesPlan plan(String name, RestrictionAudience payers) {
        return dues.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(
                        fees.id(), name, 2027, 6000L, DUE, List.of(FinanceDuesRate.group(youthGroup.id(), 2400L))),
                payers);
    }

    private static FinanceDuesEntry entryOf(List<FinanceDuesEntry> entries, StationMember who) {
        return entries.stream()
                .filter(entry -> entry.memberId() != null && entry.memberId() == who.id())
                .findFirst()
                .orElseThrow();
    }

    private static FinanceOwnDues ownOf(StationMember who, FinanceDuesPlan plan) {
        return dues.own(session(who)).stream()
                .filter(own -> own.entry().planId() == plan.id())
                .findFirst()
                .orElseThrow();
    }

    private static List<Integer> memberIdsOf(List<FinanceDuesEntry> entries) {
        return entries.stream().map(FinanceDuesEntry::memberId).toList();
    }

    private static FinanceDuesEntry reread(FinanceDuesEntry entry) {
        return duesGuards.requireEntry(session(keeper), entry.id());
    }

    private static List<Integer> planIdsOf(List<FinanceDuesPlan> plans) {
        return plans.stream().map(FinanceDuesPlan::id).toList();
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static RestrictionAudience only(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }

    private static <T extends DomainEvent> DomainEventHandler<T> recorder(Class<T> type) {
        return new DomainEventHandler<>() {
            @Override
            public Class<T> eventType() {
                return type;
            }

            @Override
            public void handle(T event) {
                published.add(event);
            }
        };
    }
}
