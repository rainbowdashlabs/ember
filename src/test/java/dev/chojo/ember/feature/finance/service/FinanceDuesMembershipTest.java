/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.DuesOverdue;
import dev.chojo.ember.event.events.DuesOwed;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ClaimReleaseKind;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.DuesFeeDraft;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.service.FinanceDuesService.DuesTarget;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Membership changes during an open period of a standing fee: joining before the due date pays and after it the join
 * rule decides; leaving before the due date lets unpaid dues go and marks paid ones as left, after it nothing
 * changes; an edited join date moves a member in or out; coming back clears the mark. Plans of their own stay as they
 * are. After the due date the members still owing are reminded once.
 */
class FinanceDuesMembershipTest extends RepositoryTestBase {
    private static final List<DomainEvent> published = new ArrayList<>();
    private static final String LEFT = "Vor dem Fälligkeitstag nicht mehr unter den Zahlenden";
    private static FinanceDuesFeeService fees;
    private static FinanceDuesService dues;
    private static FinanceDuesPeriodService periods;
    private static FinanceDuesRepository plans;
    private static FinanceSetupService setup;

    private static Station station;
    private static Account keeperAccount;
    private static StationMember keeper;
    private static FinanceAccount account;
    private static FinanceCategory income;

    @BeforeAll
    static void setup() {
        var eventBus = new DomainEventBus(Set.of(recorder(DuesOwed.class), recorder(DuesOverdue.class)));
        var accounts = new FinanceAccountRepository();
        var bookings = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        plans = new FinanceDuesRepository();
        var holders = new FinanceHolderRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver);
        var bookingService = new FinanceBookingService(
                bookings,
                accounts,
                categoryRepo,
                new FinanceInvoiceRepository(),
                plans,
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        dues = new FinanceDuesService(
                plans,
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
        fees = new FinanceDuesFeeService(new FinanceDuesFeeRepository(), plans, dues, restrictionService, stationRepo);
        periods = periodsOn("2050-01-01");
        setup = new FinanceSetupService(
                holders, accounts, bookings, restrictionService, mock(FinanceReceiptTemplates.class), financeChanges());
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookings,
                new FinanceInvoiceRepository(),
                plans,
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());

        station = stationRepo.create("Finance Membership Station");
        keeperAccount = accountRepo.create("membership-keeper@test.com", "Marta", "Keeper");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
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
                        new RestrictionAudience(
                                List.of(), List.of(), List.of(), List.of(keeper.id()), RestrictionMode.AND),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        income = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(keeperAccount.id());
    }

    @BeforeEach
    void forgetEvents() {
        published.clear();
    }

    /**
     * A member joining before the due date pays under both rules and is told so; one joining after it pays only
     * where the fee takes members in the year they join.
     */
    @Test
    void joiningBeforeOrAfterTheDueDate() {
        var group = memberGroupRepo.create(station.id(), "Neue 2051");
        var cutsOff = open(fee("Stichtag", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2051), 2051);
        var joiningYear = open(fee("Eintrittsjahr", payers(group), DuesJoinRule.JOINING_YEAR, 2051), 2051);

        var early = member("membership-early@test.com", LocalDate.of(2051, 3, 1), group);
        periodsOn("2051-03-01").reconcile(station.id(), null);
        var late = member("membership-late@test.com", LocalDate.of(2051, 5, 1), group);
        periodsOn("2051-05-01").reconcile(station.id(), null);

        assertEquals(Set.of(early.id()), memberIdsOf(cutsOff));
        assertEquals(Set.of(early.id(), late.id()), memberIdsOf(joiningYear));
        assertTrue(published.stream()
                .anyMatch(event -> event instanceof DuesOwed owed
                        && owed.planId() == cutsOff.id()
                        && owed.memberIds().equals(List.of(early.id()))
                        && owed.owed().getFirst().iban() != null));
    }

    /**
     * Getting a paying tag before the due date brings a member in, losing it lets the unpaid dues go for the reason
     * with the day marked, and getting a paying group brings them back; a group given after the due date brings
     * nobody in where the due date cuts off.
     */
    @Test
    void aGroupOrTagGivenAndTaken() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2052");
        var tag = userTagRepo.create(station.id(), "Zahlend 2052");
        var audience = new RestrictionAudience(
                List.of(), List.of(group.id()), List.of(tag.id()), List.of(), RestrictionMode.OR);
        var period = open(fee("Gruppe oder Tag", audience, DuesJoinRule.DUE_DATE_CUTS_OFF, 2052), 2052);
        var member = member("membership-tagged@test.com", LocalDate.of(2020, 1, 1), null);
        var late = member("membership-late-group@test.com", LocalDate.of(2020, 1, 1), null);

        userTagRepo.addMember(tag.id(), member.id());
        periodsOn("2052-02-01").reconcile(station.id(), null);
        assertEquals(DuesStatus.OPEN, entryOf(period, member).status());

        userTagRepo.removeMember(tag.id(), member.id());
        periodsOn("2052-03-01").reconcile(station.id(), null);
        var gone = entryOf(period, member);
        assertEquals(DuesStatus.WAIVED, gone.status());
        assertEquals(LEFT, gone.waiveReason());
        assertEquals(LocalDate.of(2052, 3, 1), gone.leftOn());

        memberGroupRepo.addMember(group.id(), member.id());
        published.clear();
        periodsOn("2052-03-15").reconcile(station.id(), null);
        var back = entryOf(period, member);
        assertEquals(DuesStatus.OPEN, back.status());
        assertNull(back.leftOn());
        assertTrue(published.stream()
                .anyMatch(event -> event instanceof DuesOwed owed
                        && owed.planId() == period.id()
                        && owed.memberIds().equals(List.of(member.id()))));

        memberGroupRepo.addMember(group.id(), late.id());
        periodsOn("2052-04-15").reconcile(station.id(), null);
        assertFalse(memberIdsOf(period).contains(late.id()));
    }

    /**
     * A member leaving with nothing paid has the claim let go as left, recorded as done by the system, and owes it
     * again on coming back; dues let go by hand stay let go when a member marked as left comes back.
     */
    @Test
    void aLeaversClaimIsReleasedAsLeftAndOwedAgainOnReturn() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2061");
        var period = open(fee("Austritt", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2061), 2061);
        var leaver = member("membership-claim-left@test.com", LocalDate.of(2020, 1, 1), group);
        var waived = member("membership-claim-waived@test.com", LocalDate.of(2020, 1, 1), group);
        periodsOn("2061-02-01").reconcile(station.id(), null);
        var claimId = claimOf(period, leaver).id();
        var waivedEntry = dues.waive(stationSession(keeper), entryOf(period, waived), "Ehrenmitglied");

        memberGroupRepo.removeMember(group.id(), leaver.id());
        memberGroupRepo.removeMember(group.id(), waived.id());
        periodsOn("2061-03-01").reconcile(station.id(), null);

        var left = claimOf(period, leaver);
        assertEquals(ClaimState.RELEASED, left.state());
        assertEquals(ClaimReleaseKind.LEFT, left.releaseKind());
        assertEquals(LEFT, left.releaseNote());
        var released = new FinanceChangeRepository()
                .ofSubject(station.id(), ChangeSubject.CLAIM, claimId).stream()
                        .filter(change -> change.action() == ChangeAction.RELEASED)
                        .toList();
        assertEquals(1, released.size(), released::toString);
        assertEquals(ChangeActorKind.SYSTEM, released.getFirst().actorKind());
        assertEquals(ClaimReleaseKind.WAIVED, claimOf(period, waived).releaseKind());
        plans.setLeftOn(waivedEntry.id(), LocalDate.of(2061, 3, 1));

        memberGroupRepo.addMember(group.id(), leaver.id());
        memberGroupRepo.addMember(group.id(), waived.id());
        periodsOn("2061-03-15").reconcile(station.id(), null);

        assertEquals(ClaimState.OPEN, claimOf(period, leaver).state());
        assertNull(claimOf(period, leaver).releaseKind());
        var stillWaived = claimOf(period, waived);
        assertEquals(ClaimState.RELEASED, stillWaived.state());
        assertEquals(ClaimReleaseKind.WAIVED, stillWaived.releaseKind());
        assertNull(entryOf(period, waived).leftOn());
    }

    /**
     * An edited join date that now lies before the due date brings a member in even after the due date, and one
     * moved past the due date lets the unpaid dues go again.
     */
    @Test
    void anEditedJoinDateMovesAMemberInAndOut() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2053");
        var member = member("membership-edited@test.com", LocalDate.of(2054, 1, 1), group);
        var period = open(fee("Eintrittsdatum", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2053), 2053);
        assertFalse(memberIdsOf(period).contains(member.id()));

        stationMemberRepo.setJoinDate(member.id(), LocalDate.of(2053, 1, 10));
        periodsOn("2053-06-01").reconcile(station.id(), member.id());
        assertEquals(DuesStatus.OPEN, entryOf(period, member).status());

        stationMemberRepo.setJoinDate(member.id(), LocalDate.of(2053, 8, 1));
        periodsOn("2053-09-01").reconcile(station.id(), member.id());
        var moved = entryOf(period, member);
        assertEquals(DuesStatus.WAIVED, moved.status());
        assertEquals(LocalDate.of(2053, 9, 1), moved.leftOn());
    }

    /**
     * A leaver who paid part stays owing for the bookkeepers, marked as left, and the mark goes when they return; a
     * leaver who paid in full has nothing left and stays unmarked.
     */
    @Test
    void aLeaverWhoPaidPartIsMarkedAndKept() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2054");
        var member = member("membership-part@test.com", LocalDate.of(2020, 1, 1), group);
        var settled = member("membership-settled@test.com", LocalDate.of(2020, 1, 1), group);
        var period = open(fee("Teilzahlung", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2054), 2054);
        dues.pay(stationSession(keeper), entryOf(period, member), LocalDate.of(2054, 2, 1), 1000L, null);
        dues.pay(stationSession(keeper), entryOf(period, settled), LocalDate.of(2054, 2, 1), null, null);

        memberGroupRepo.removeMember(group.id(), member.id());
        memberGroupRepo.removeMember(group.id(), settled.id());
        periodsOn("2054-03-01").reconcile(station.id(), null);
        assertNull(entryOf(period, settled).leftOn());
        assertEquals(DuesStatus.PAID, entryOf(period, settled).status());
        var left = entryOf(period, member);
        assertEquals(DuesStatus.OPEN, left.status());
        assertEquals(1000L, left.paidCents());
        assertEquals(LocalDate.of(2054, 3, 1), left.leftOn());

        memberGroupRepo.addMember(group.id(), member.id());
        periodsOn("2054-04-01").reconcile(station.id(), null);
        assertNull(entryOf(period, member).leftOn());
    }

    /** Leaving after the due date changes nothing: the dues stay owed. */
    @Test
    void leavingAfterTheDueDateChangesNothing() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2055");
        var member = member("membership-after@test.com", LocalDate.of(2020, 1, 1), group);
        var period = open(fee("Danach", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2055), 2055);

        memberGroupRepo.removeMember(group.id(), member.id());
        periodsOn("2055-05-01").reconcile(station.id(), null);

        var entry = entryOf(period, member);
        assertEquals(DuesStatus.OPEN, entry.status());
        assertNull(entry.leftOn());
    }

    /** On the due date itself a member leaving still owes, and a member joining pays. */
    @Test
    void theDueDateItselfStillOwes() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2058");
        var leaving = member("membership-due-leaving@test.com", LocalDate.of(2020, 1, 1), group);
        var period = open(fee("Stichtag selbst", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2058), 2058);

        memberGroupRepo.removeMember(group.id(), leaving.id());
        var joining = member("membership-due-joining@test.com", LocalDate.of(2058, 3, 31), group);
        periodsOn("2058-03-31").reconcile(station.id(), null);

        var stays = entryOf(period, leaving);
        assertEquals(DuesStatus.OPEN, stays.status());
        assertNull(stays.leftOn());
        assertEquals(DuesStatus.OPEN, entryOf(period, joining).status());
    }

    /**
     * Who owes under a period follows the fee's payers: members are neither added nor removed by hand there, while
     * a member's dues are still let go and owed again by hand.
     */
    @Test
    void aPeriodTakesNoMembersByHand() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2059");
        var member = member("membership-hand@test.com", LocalDate.of(2020, 1, 1), group);
        var other = member("membership-other@test.com", LocalDate.of(2020, 1, 1), null);
        var period = open(fee("Von Hand", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2059), 2059);
        var entry = entryOf(period, member);

        assertRefused(
                FinanceRefusal.DUES_PERIOD_PAYERS_FROM_FEE,
                () -> dues.addMembers(
                        stationSession(keeper),
                        period,
                        new RestrictionAudience(
                                List.of(), List.of(), List.of(), List.of(other.id()), RestrictionMode.OR)));
        assertRefused(
                FinanceRefusal.DUES_PERIOD_PAYERS_FROM_FEE, () -> dues.removeEntry(stationSession(keeper), entry));
        assertEquals(
                DuesStatus.WAIVED,
                dues.waive(stationSession(keeper), entry, "Ehrenmitglied").status());
        assertEquals(
                DuesStatus.OPEN, dues.unwaive(stationSession(keeper), entry).status());
    }

    /** A period whose fee cannot be read is skipped, and the next period of the station is still brought in line. */
    @Test
    void oneFailingPeriodKeepsNoOtherFromFollowing() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2060");
        var brokenFee = fee("Kaputt", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2060);
        var goodFee = fee("Heil", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2060);
        open(brokenFee, 2060);
        var good = open(goodFee, 2060);
        var member = member("membership-after-failure@test.com", LocalDate.of(2020, 1, 1), group);
        var feeRepo = mock(FinanceDuesFeeRepository.class);
        when(feeRepo.findFee(station.id(), brokenFee.id())).thenThrow(new IllegalStateException("unreadable"));
        when(feeRepo.findFee(station.id(), goodFee.id())).thenReturn(Optional.of(goodFee));
        var guarded = new FinanceDuesPeriodService(
                feeRepo,
                plans,
                dues,
                restrictionService,
                stationMemberRepo,
                stationRepo,
                Clock.fixed(Instant.parse("2060-02-01T12:00:00Z"), ZoneOffset.UTC));

        guarded.reconcile(station.id(), null);

        assertEquals(DuesStatus.OPEN, entryOf(good, member).status());
    }

    /** A period that opened only after its due date sends no reminder; its members were just asked to pay. */
    @Test
    void aPeriodOpenedAfterItsDueDateSendsNoReminder() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2026");
        var fee = fee("Spät", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF);
        int late = plans.createPlan(
                station.id(), account.id(), income.id(), "Spät 2026", 2026, 6000, LocalDate.of(2026, 3, 31), null);
        assertTrue(plans.setFee(late, fee.id()));
        var period = plans.findPlan(station.id(), late).orElseThrow();
        var afterDue = Instant.parse("2026-04-01T00:00:00Z");
        assertTrue(period.createdAt().isAfter(afterDue));

        assertEquals(0, periods.remind(List.of(period), period.createdAt().plusSeconds(86_400)));
        assertTrue(
                plans.findUnremindedPeriods(LocalDate.of(2026, 3, 1)).stream().anyMatch(found -> found.id() == late));
    }

    /** A plan of its own keeps its dues whoever comes or goes, and sends no reminder. */
    @Test
    void plansOfTheirOwnAreLeftAlone() {
        var group = memberGroupRepo.create(station.id(), "Eigen 2056");
        var member = member("membership-own@test.com", LocalDate.of(2020, 1, 1), group);
        var plan = dues.create(
                stationSession(keeper),
                account.id(),
                new DuesPlanDraft(income.id(), "Eigen 2056", 2056, 6000L, LocalDate.of(2056, 12, 31), List.of()),
                payers(group));

        memberGroupRepo.removeMember(group.id(), member.id());
        periodsOn("2056-03-01").reconcile(station.id(), null);

        var entry = plans.findEntryOf(plan.id(), member.id()).orElseThrow();
        assertEquals(DuesStatus.OPEN, entry.status());
        assertNull(entry.leftOn());
        assertFalse(dues.remindOverdue(plan));
        assertFalse(plans.claimOverdueReminder(plan.id()));
    }

    /**
     * The day after the due date the members still owing are reminded once, with what is left and where to pay it;
     * members who paid or whose dues were let go are not.
     */
    @Test
    void theOverdueReminderGoesOutOnceToThoseStillOwing() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2057");
        var owing = member("membership-owing@test.com", LocalDate.of(2020, 1, 1), group);
        var paid = member("membership-paid@test.com", LocalDate.of(2020, 1, 1), group);
        var waived = member("membership-waived@test.com", LocalDate.of(2020, 1, 1), group);
        var period = open(fee("Erinnerung", payers(group), DuesJoinRule.DUE_DATE_CUTS_OFF, 2057), 2057);
        dues.pay(stationSession(keeper), entryOf(period, owing), LocalDate.of(2057, 2, 1), 1000L, null);
        dues.pay(stationSession(keeper), entryOf(period, paid), LocalDate.of(2057, 2, 1), null, null);
        dues.waive(stationSession(keeper), entryOf(period, waived), null);
        var current = plans.findPlan(station.id(), period.id()).orElseThrow();

        assertTrue(plans.findUnremindedPeriods(LocalDate.of(2057, 3, 1)).stream()
                .anyMatch(found -> found.id() == period.id()));
        assertEquals(0, periods.remind(List.of(current), Instant.parse("2057-03-31T20:00:00Z")));
        published.clear();
        assertEquals(1, periods.remind(List.of(current), Instant.parse("2057-04-01T08:00:00Z")));
        assertEquals(0, periods.remind(List.of(current), Instant.parse("2057-04-02T08:00:00Z")));

        var reminders = published.stream()
                .filter(event -> event instanceof DuesOverdue)
                .map(DuesOverdue.class::cast)
                .toList();
        assertEquals(1, reminders.size());
        var owed = reminders.getFirst().owed();
        assertEquals(
                List.of(owing.id()), owed.stream().map(DuesOwed.Owed::memberId).toList());
        assertEquals(5000L, owed.getFirst().amountCents());
        assertEquals("Förderverein", owed.getFirst().payee());
        assertEquals("DE89370400440532013000", owed.getFirst().iban());
        assertTrue(owed.getFirst().purpose().startsWith(entryOf(period, owing).reference()));
        assertFalse(plans.findUnremindedPeriods(LocalDate.of(2057, 3, 1)).stream()
                .anyMatch(found -> found.id() == period.id()));
    }

    private static FinanceDuesPeriodService periodsOn(String day) {
        return new FinanceDuesPeriodService(
                new FinanceDuesFeeRepository(),
                plans,
                dues,
                restrictionService,
                stationMemberRepo,
                stationRepo,
                Clock.fixed(Instant.parse(day + "T12:00:00Z"), ZoneOffset.UTC));
    }

    private static FinanceDuesPlan open(FinanceDuesFee fee, int year) {
        assertEquals(1, periods.openIfDue(fee, LocalDate.of(year, 1, 1)));
        return plans.findPeriods(station.id(), List.of(fee.id())).getFirst();
    }

    private static FinanceDuesFee fee(String name, RestrictionAudience payers, DuesJoinRule rule) {
        return fees.create(
                stationSession(keeper),
                DuesTarget.own(account.id()),
                null,
                new DuesFeeDraft(income.id(), name, 6000L, 1, 1, 3, 31, List.of(), payers, rule, false));
    }

    /** A fee set up on the first of January of its first year, so no year before it is opened late. */
    private static FinanceDuesFee fee(String name, RestrictionAudience payers, DuesJoinRule rule, int firstYear) {
        var then = new FinanceDuesFeeService(
                new FinanceDuesFeeRepository(),
                plans,
                dues,
                restrictionService,
                stationRepo,
                Clock.fixed(Instant.parse(firstYear + "-01-01T12:00:00Z"), ZoneOffset.UTC));
        return then.create(
                stationSession(keeper),
                DuesTarget.own(account.id()),
                null,
                new DuesFeeDraft(income.id(), name, 6000L, 1, 1, 3, 31, List.of(), payers, rule, false, firstYear));
    }

    private static RestrictionAudience payers(MemberGroup group) {
        return new RestrictionAudience(List.of(), List.of(group.id()), List.of(), List.of(), RestrictionMode.OR);
    }

    private static StationMember member(String email, LocalDate joined, MemberGroup group) {
        var member = stationMemberRepo.create(
                station.id(), accountRepo.create(email, "Mira", "Member").id());
        stationMemberRepo.setJoinDate(member.id(), joined);
        if (group != null) memberGroupRepo.addMember(group.id(), member.id());
        return member;
    }

    private static FinanceDuesEntry entryOf(FinanceDuesPlan plan, StationMember who) {
        return plans.findEntryOf(plan.id(), who.id()).orElseThrow();
    }

    private static FinanceClaim claimOf(FinanceDuesPlan plan, StationMember who) {
        return new FinanceClaimRepository()
                .findByDuesEntry(entryOf(plan, who).id())
                .orElseThrow();
    }

    private static Set<Integer> memberIdsOf(FinanceDuesPlan plan) {
        return plans.findEntries(plan.id()).stream()
                .map(FinanceDuesEntry::memberId)
                .collect(Collectors.toSet());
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
