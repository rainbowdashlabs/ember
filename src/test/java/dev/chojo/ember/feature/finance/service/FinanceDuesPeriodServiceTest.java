/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.DuesOwed;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.DuesFeeDraft;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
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
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Opening the yearly periods of standing fees: on the request date and not before, late within the year after a
 * missed run and never twice, never for a year gone, for the payers whose join date lets them pay, at the lowest
 * matching rate, and with one notice per payer carrying where to pay. A period keeps its year and stays.
 */
class FinanceDuesPeriodServiceTest extends RepositoryTestBase {
    private static final List<DomainEvent> published = new ArrayList<>();
    private static FinanceDuesFeeService fees;
    private static FinanceDuesService dues;
    private static FinanceDuesPeriodService periods;
    private static FinanceDuesRepository plans;
    private static FinanceSetupService setup;

    private static Station station;
    private static Station elsewhere;
    private static Account keeperAccount;
    private static StationMember keeper;
    private static int holderId;
    private static FinanceAccount account;
    private static FinanceCategory income;

    @BeforeAll
    static void setup() {
        var eventBus = new DomainEventBus(Set.of(recorder()));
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
        var feeRepo = new FinanceDuesFeeRepository();
        fees = new FinanceDuesFeeService(feeRepo, plans, dues, restrictionService, stationRepo);
        periods =
                new FinanceDuesPeriodService(feeRepo, plans, dues, restrictionService, stationMemberRepo, stationRepo);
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

        station = stationRepo.create("Finance Period Station");
        elsewhere = stationRepo.create("Finance Period Elsewhere");
        keeperAccount = accountRepo.create("period-keeper@test.com", "Petra", "Keeper");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        holderId = holder.id();
        account = bankAccount("Girokonto");
        income = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        accountRepo.delete(keeperAccount.id());
    }

    @BeforeEach
    void forgetEvents() {
        published.clear();
    }

    /** A period opens on the request date and not the day before, as a plan of the fee's terms naming the fee. */
    @Test
    void aPeriodOpensOnTheRequestDateAndNotBefore() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2031");
        var payer = member(group, "period-2031@test.com", LocalDate.of(2020, 1, 1));
        var fee = fee(2031, "Beitrag", group, 2, 1, 3, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account);

        assertEquals(0, periods.openIfDue(fee, LocalDate.of(2031, 1, 31)));
        assertFalse(plans.hasPeriod(fee.id(), 2031));
        assertEquals(1, periods.openIfDue(fee, LocalDate.of(2031, 2, 1)));
        assertEquals(0, periods.openIfDue(fee, LocalDate.of(2031, 2, 1)));

        var period = only(fee);
        assertEquals("Beitrag 2031", period.name());
        assertEquals(2031, period.year());
        assertEquals(LocalDate.of(2031, 3, 31), period.dueOn());
        assertEquals(fee.id(), period.feeId());
        assertEquals(account.id(), period.accountId());
        assertEquals(income.id(), period.categoryId());
        assertTrue(period.membersRaise());
        assertEquals(List.of(payer.id()), memberIdsOf(plans.findEntries(period.id())));
    }

    /**
     * A run missed on the request date is made up later in the same year, through the moment of a run as well, and
     * a period already open is never opened again.
     */
    @Test
    void aMissedRunOpensLaterInTheYearAndNeverTwice() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2032");
        member(group, "period-2032@test.com", LocalDate.of(2020, 1, 1));
        var fee = fee(2032, "Nachgeholt", group, 1, 15, 3, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account);

        assertEquals(1, periods.open(List.of(fee), Instant.parse("2032-06-10T08:00:00Z")));
        assertEquals(0, periods.open(List.of(fee), Instant.parse("2032-12-31T23:00:00Z")));
        assertTrue(dues.openPeriod(fee, 2032, List.of()).isEmpty());
        assertEquals(1, plans.findPeriods(station.id(), List.of(fee.id())).size());
    }

    /**
     * A December run missed over New Year opens the old year late in January, for the payers of that moment and with
     * the request to pay; the new year opens on its own request date.
     */
    @Test
    void aRunMissedOverNewYearOpensTheOldYearLate() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2033");
        var stays = member(group, "period-2033@test.com", LocalDate.of(2020, 1, 1));
        var leaves = member(group, "period-2033-gone@test.com", LocalDate.of(2020, 1, 1));
        var fee = fee(2033, "Dezember", group, 12, 1, 12, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account);
        memberGroupRepo.removeMember(group.id(), leaves.id());

        assertEquals(1, periods.openIfDue(fee, LocalDate.of(2034, 1, 5)));
        var late = only(fee);
        assertEquals(2033, late.year());
        assertEquals(List.of(stays.id()), memberIdsOf(plans.findEntries(late.id())));
        assertTrue(
                published.stream().anyMatch(event -> event instanceof DuesOwed notice && notice.planId() == late.id()));

        assertEquals(0, periods.openIfDue(fee, LocalDate.of(2034, 1, 6)));
        assertEquals(0, periods.openIfDue(fee, LocalDate.of(2034, 11, 30)));
        assertEquals(1, periods.openIfDue(fee, LocalDate.of(2034, 12, 1)));
        assertEquals(Set.of(2033, 2034), yearsOf(fee));
    }

    /**
     * A late run reaches one year back and never before the fee's first year: two years missed lose the older one,
     * and a fee in its first year opens nothing for the year before.
     */
    @Test
    void aLateRunReachesOneYearBackFromTheFirstYearOn() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2047");
        member(group, "period-2047@test.com", LocalDate.of(2020, 1, 1));
        var twoMissed = fee(2047, "Zwei verpasst", group, 3, 1, 3, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account);
        var firstYear = fee(2047, "Erstes Jahr", group, 3, 1, 3, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account);

        assertEquals(2, periods.openIfDue(twoMissed, LocalDate.of(2049, 6, 1)));
        assertEquals(Set.of(2048, 2049), yearsOf(twoMissed));
        assertEquals(1, periods.openIfDue(firstYear, LocalDate.of(2047, 6, 1)));
        assertEquals(Set.of(2047), yearsOf(firstYear));
    }

    /**
     * A fee taken back into use opens none of the years it was archived: the year before is caught up only where
     * its request date came on or after the day the fee was taken back. Taking back a fee still in use keeps that
     * day, and the run counts every period it opened.
     */
    @Test
    void aFeeTakenBackIntoUseCatchesUpNoArchivedYear() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2050");
        member(group, "period-2050@test.com", LocalDate.of(2020, 1, 1));
        var afterRequest = fee(2049, "Spät zurück", group, 6, 1, 6, 30, DuesJoinRule.DUE_DATE_CUTS_OFF, account);
        var beforeRequest = fee(2049, "Früh zurück", group, 6, 1, 6, 30, DuesJoinRule.DUE_DATE_CUTS_OFF, account);
        var onRequest = fee(2049, "Am Tag zurück", group, 6, 1, 6, 30, DuesJoinRule.DUE_DATE_CUTS_OFF, account);
        fees.archive(session(keeper), afterRequest);
        fees.archive(session(keeper), beforeRequest);
        fees.archive(session(keeper), onRequest);
        var lateBack = feesAt("2049-06-02T12:00:00Z").reactivate(session(keeper), afterRequest);
        var earlyBack = feesAt("2049-05-31T12:00:00Z").reactivate(session(keeper), beforeRequest);
        var sameDayBack = feesAt("2049-06-01T12:00:00Z").reactivate(session(keeper), onRequest);
        var takenAgain = feesAt("2049-06-05T12:00:00Z").reactivate(session(keeper), earlyBack);
        assertEquals(LocalDate.of(2049, 6, 2), lateBack.reactivatedOn());
        assertEquals(LocalDate.of(2049, 5, 31), takenAgain.reactivatedOn());

        assertEquals(1, periods.openIfDue(lateBack, LocalDate.of(2050, 6, 1)));
        assertEquals(Set.of(2050), yearsOf(lateBack));
        assertEquals(2, periods.openIfDue(takenAgain, LocalDate.of(2050, 6, 1)));
        assertEquals(Set.of(2049, 2050), yearsOf(takenAgain));
        assertEquals(2, periods.open(List.of(sameDayBack), Instant.parse("2050-06-01T08:00:00Z")));
        assertEquals(Set.of(2049, 2050), yearsOf(sameDayBack));
    }

    /**
     * Joining on or before the due date pays under both rules, also between the request and the due date; joining
     * after the due date pays only where the fee takes members in the year they join, and joining in a later year
     * pays under neither. Each pays the lowest of the rates matching their groups and tags.
     */
    @Test
    void theJoinDateAndTheJoinRuleDecideWhoPays() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2035");
        var early = member(group, "period-early@test.com", LocalDate.of(2020, 1, 1));
        var between = member(group, "period-between@test.com", LocalDate.of(2035, 2, 15));
        var late = member(group, "period-late@test.com", LocalDate.of(2035, 5, 1));
        var future = member(group, "period-future@test.com", LocalDate.of(2036, 1, 10));
        var helpers = userTagRepo.create(station.id(), "Helfer 2035");
        userTagRepo.addMember(helpers.id(), early.id());
        var youth = memberGroupRepo.create(station.id(), "Jugend 2035");
        memberGroupRepo.addMember(youth.id(), early.id());
        memberGroupRepo.addMember(youth.id(), between.id());
        var rates = List.of(FinanceDuesRate.group(youth.id(), 2400L), FinanceDuesRate.tag(helpers.id(), 1800L));
        var cutsOff = fee(2035, "Stichtag", group, 2, 1, 3, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account, rates);
        var joiningYear = fee(2035, "Eintrittsjahr", group, 2, 1, 3, 31, DuesJoinRule.JOINING_YEAR, account, rates);

        assertEquals(1, periods.openIfDue(cutsOff, LocalDate.of(2035, 6, 1)));
        assertEquals(1, periods.openIfDue(joiningYear, LocalDate.of(2035, 6, 1)));

        var cut = plans.findEntries(only(cutsOff).id());
        assertEquals(Set.of(early.id(), between.id()), Set.copyOf(memberIdsOf(cut)));
        var joined = plans.findEntries(only(joiningYear).id());
        assertEquals(Set.of(early.id(), between.id(), late.id()), Set.copyOf(memberIdsOf(joined)));
        assertFalse(memberIdsOf(joined).contains(future.id()));
        assertEquals(1800L, entryOf(joined, early).amountCents());
        assertEquals(2400L, entryOf(joined, between).amountCents());
        assertEquals(6000L, entryOf(joined, late).amountCents());
    }

    /** An archived fee and a fee on an archived account open nothing. */
    @Test
    void anArchivedFeeOrAccountOpensNothing() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2037");
        member(group, "period-2037@test.com", LocalDate.of(2020, 1, 1));
        var archivedFee = fees.archive(
                session(keeper), fee(2037, "Archiviert", group, 1, 1, 1, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account));
        var spare = bankAccount("Sparbuch 2037");
        var onSpare = fee(2037, "Gesperrt", group, 1, 1, 1, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, spare);
        setup.setArchived(spare.id(), true, SYSTEM_ACTOR);

        assertEquals(0, periods.openIfDue(archivedFee, LocalDate.of(2037, 2, 1)));
        assertEquals(0, periods.openIfDue(onSpare, LocalDate.of(2037, 2, 1)));
        assertFalse(plans.hasPeriod(archivedFee.id(), 2037));
        assertFalse(plans.hasPeriod(onSpare.id(), 2037));
    }

    /** The hourly run reads every fee in use with its rates and leaves archived fees out. */
    @Test
    void theRunReadsTheFeesInUseWithTheirRates() {
        var group = memberGroupRepo.create(station.id(), "Laufende Gebühren");
        var youth = memberGroupRepo.create(station.id(), "Laufende Jugend");
        var rates = List.of(FinanceDuesRate.group(youth.id(), 2400L));
        var inUse = fee(2038, "In Gebrauch 2038", group, 1, 1, 1, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account, rates);
        var archived = fees.archive(
                session(keeper),
                fee(2038, "Archiviert 2038", group, 1, 1, 1, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account));

        var read = new FinanceDuesFeeRepository()
                .findActive().stream()
                        .filter(fee -> fee.stationId() == station.id())
                        .toList();

        var found =
                read.stream().filter(fee -> fee.id() == inUse.id()).findFirst().orElseThrow();
        assertEquals(rates, found.rates());
        assertTrue(read.stream().noneMatch(fee -> fee.id() == archived.id()));
    }

    /** Each payer is notified once of what they owe, with the payee, the IBAN and the purpose with the reference. */
    @Test
    void eachPayerIsNotifiedOnceWithWhereToPay() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2038");
        var first = member(group, "period-first@test.com", LocalDate.of(2020, 1, 1));
        var second = member(group, "period-second@test.com", LocalDate.of(2020, 1, 1));
        var fee = fee(2038, "Mitgliedsbeitrag", group, 1, 10, 3, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account);

        assertEquals(1, periods.openIfDue(fee, LocalDate.of(2038, 1, 10)));

        var period = only(fee);
        var owed = published.stream()
                .filter(event -> event instanceof DuesOwed notice && notice.planId() == period.id())
                .map(DuesOwed.class::cast)
                .toList();
        assertEquals(1, owed.size());
        assertEquals(Set.of(first.id(), second.id()), Set.copyOf(owed.getFirst().memberIds()));
        var entries = plans.findEntries(period.id());
        for (var notice : owed.getFirst().owed()) {
            var entry = entries.stream()
                    .filter(found -> Integer.valueOf(notice.memberId()).equals(found.memberId()))
                    .findFirst()
                    .orElseThrow();
            assertEquals(6000L, notice.amountCents());
            assertEquals("Förderverein", notice.payee());
            assertEquals("DE89370400440532013000", notice.iban());
            assertTrue(notice.purpose().startsWith(entry.reference() + " Mitgliedsbeitrag 2038"));
        }
    }

    /** A period keeps its year and stays, since the fee would otherwise open it again; other changes go through. */
    @Test
    void aPeriodKeepsItsYearAndStays() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2039");
        member(group, "period-2039@test.com", LocalDate.of(2020, 1, 1));
        var fee = fee(2039, "Fest", group, 1, 1, 3, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account);
        assertEquals(1, periods.openIfDue(fee, LocalDate.of(2039, 1, 1)));
        var period = only(fee);

        assertRefused(
                FinanceRefusal.DUES_PERIOD_YEAR_FIXED,
                () -> dues.update(session(keeper), period, change(period, 2040)));
        assertRefused(FinanceRefusal.DUES_PERIOD_STAYS, () -> dues.delete(session(keeper), period));
        assertEquals(
                7000L,
                dues.update(session(keeper), period, change(period, 2039)).amountCents());
    }

    /** A plan becomes the period only of a fee of its own station. */
    @Test
    void aPeriodComesOnlyFromAFeeOfItsOwnStation() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2040");
        var fee = fee(2040, "Eigen", group, 1, 1, 3, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account);
        int foreignPlan =
                plans.createPlan(elsewhere.id(), null, null, "Fremd", 2040, 100, LocalDate.of(2040, 3, 31), null);

        assertFalse(plans.setFee(foreignPlan, fee.id()));
        assertFalse(plans.hasPeriod(fee.id(), 2040));
    }

    /**
     * Left out, the first year is this year while the request date has not passed, else the next: a November fee
     * set up in December opens nothing this year, a January fee set up on the second of January starts this year.
     * Entered as this year after the request date, the fee opens this year.
     */
    @Test
    void theFirstYearFollowsTheRequestDateOrIsChosen() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2041");
        member(group, "period-2041@test.com", LocalDate.of(2020, 1, 1));
        var december = feesAt("2041-12-06T12:00:00Z");

        var november = december.create(
                session(keeper), DuesTarget.own(account.id()), null, draft("November", group, 11, 1, null));
        assertEquals(2042, november.firstYear());
        assertEquals(0, periods.openIfDue(november, LocalDate.of(2041, 12, 6)));
        assertEquals(1, periods.openIfDue(november, LocalDate.of(2042, 11, 1)));

        var chosen = december.create(
                session(keeper), DuesTarget.own(account.id()), null, draft("Gewählt", group, 11, 1, 2041));
        assertEquals(2041, chosen.firstYear());
        assertEquals(1, periods.openIfDue(chosen, LocalDate.of(2041, 12, 6)));

        var january = feesAt("2044-01-02T12:00:00Z")
                .create(session(keeper), DuesTarget.own(account.id()), null, draft("Januar", group, 1, 15, null));
        assertEquals(2044, january.firstYear());
    }

    /**
     * The first year is this year or the next, and changes only while the fee has opened no period.
     */
    @Test
    void theFirstYearIsInRangeAndFixedOnceAPeriodOpened() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2046");
        member(group, "period-2046@test.com", LocalDate.of(2020, 1, 1));
        var now = feesAt("2046-06-01T12:00:00Z");
        var target = DuesTarget.own(account.id());

        assertRefused(
                FinanceRefusal.DUES_FEE_FIRST_YEAR_OUT_OF_RANGE,
                () -> now.create(session(keeper), target, null, draft("Zu früh", group, 1, 1, 2045)));
        assertRefused(
                FinanceRefusal.DUES_FEE_FIRST_YEAR_OUT_OF_RANGE,
                () -> now.create(session(keeper), target, null, draft("Zu spät", group, 1, 1, 2048)));
        var fee = now.create(session(keeper), target, null, draft("Verschoben", group, 1, 1, 2047));
        var moved = now.update(session(keeper), fee, draft("Verschoben", group, 1, 1, 2046));
        assertEquals(2046, moved.firstYear());
        assertEquals(1, periods.openIfDue(moved, LocalDate.of(2046, 6, 1)));

        assertRefused(
                FinanceRefusal.DUES_FEE_FIRST_YEAR_FIXED,
                () -> now.update(session(keeper), moved, draft("Verschoben", group, 1, 1, 2047)));
        assertEquals(
                2046,
                now.update(session(keeper), moved, draft("Umbenannt", group, 1, 1, null))
                        .firstYear());
    }

    /** A station whose zone cannot be read keeps only its own fee from opening, not the fees after it. */
    @Test
    void oneFeeFailingKeepsNoOtherFeeFromOpening() {
        var group = memberGroupRepo.create(station.id(), "Zahlende 2045");
        member(group, "period-2045@test.com", LocalDate.of(2020, 1, 1));
        var fee = fee(2045, "Weiter", group, 1, 1, 3, 31, DuesJoinRule.DUE_DATE_CUTS_OFF, account);
        var broken = new FinanceDuesFee(
                -1,
                elsewhere.id(),
                null,
                null,
                null,
                null,
                null,
                "Kaputt",
                100,
                1,
                1,
                1,
                31,
                2027,
                DuesJoinRule.DUE_DATE_CUTS_OFF,
                false,
                true,
                null,
                List.of(),
                RestrictionAudience.empty(),
                List.of(),
                Instant.EPOCH,
                Instant.EPOCH);
        var stations = mock(StationRepository.class);
        when(stations.findById(elsewhere.id())).thenThrow(new IllegalStateException("zone unreadable"));
        when(stations.findById(station.id())).thenReturn(Optional.of(station));
        var guarded = new FinanceDuesPeriodService(
                new FinanceDuesFeeRepository(), plans, dues, restrictionService, stationMemberRepo, stations);

        assertEquals(1, guarded.open(List.of(broken, fee), Instant.parse("2045-02-01T08:00:00Z")));
        assertTrue(plans.hasPeriod(fee.id(), 2045));
    }

    /**
     * The task runs hourly, starts a few minutes after the start, opens the due periods of the active fees and
     * reminds the members still owing under the periods past their due date.
     */
    @Test
    void theTaskOpensTheDuePeriodsHourly() {
        var feeRepo = mock(FinanceDuesFeeRepository.class);
        when(feeRepo.findActive()).thenReturn(List.of());
        var planRepo = mock(FinanceDuesRepository.class);
        when(planRepo.findUnremindedPeriods(any())).thenReturn(List.of());
        var task = new FinanceDuesPeriodService(
                        feeRepo, planRepo, dues, restrictionService, stationMemberRepo, stationRepo)
                .scheduledTasks()
                .getFirst();

        task.work().run();

        verify(feeRepo).findActive();
        verify(planRepo).findUnremindedPeriods(any());
        assertEquals("finance-dues-periods", task.name());
        assertEquals(Schedule.fixedDelay(Duration.ofMinutes(3), Duration.ofHours(1)), task.schedule());
    }

    private static DuesPlanDraft change(FinanceDuesPlan period, int year) {
        return new DuesPlanDraft(
                period.categoryId(), period.name(), year, 7000L, period.dueOn(), period.rates(), period.membersRaise());
    }

    private static FinanceDuesFee fee(
            int firstYear,
            String name,
            MemberGroup payers,
            int requestMonth,
            int requestDay,
            int dueMonth,
            int dueDay,
            DuesJoinRule rule,
            FinanceAccount target) {
        return fee(firstYear, name, payers, requestMonth, requestDay, dueMonth, dueDay, rule, target, List.of());
    }

    /** A fee set up on the first of January of its first year, so no year before it is opened late. */
    private static FinanceDuesFee fee(
            int firstYear,
            String name,
            MemberGroup payers,
            int requestMonth,
            int requestDay,
            int dueMonth,
            int dueDay,
            DuesJoinRule rule,
            FinanceAccount target,
            List<FinanceDuesRate> rates) {
        return feesAt(firstYear + "-01-01T12:00:00Z")
                .create(
                        session(keeper),
                        DuesTarget.own(target.id()),
                        null,
                        new DuesFeeDraft(
                                income.id(),
                                name,
                                6000L,
                                requestMonth,
                                requestDay,
                                dueMonth,
                                dueDay,
                                rates,
                                new RestrictionAudience(
                                        List.of(), List.of(payers.id()), List.of(), List.of(), RestrictionMode.OR),
                                rule,
                                true,
                                firstYear));
    }

    private static FinanceDuesFeeService feesAt(String instant) {
        return new FinanceDuesFeeService(
                new FinanceDuesFeeRepository(),
                plans,
                dues,
                restrictionService,
                stationRepo,
                Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }

    private static DuesFeeDraft draft(
            String name, MemberGroup payers, int requestMonth, int requestDay, Integer firstYear) {
        return new DuesFeeDraft(
                income.id(),
                name,
                6000L,
                requestMonth,
                requestDay,
                12,
                31,
                List.of(),
                new RestrictionAudience(List.of(), List.of(payers.id()), List.of(), List.of(), RestrictionMode.OR),
                DuesJoinRule.DUE_DATE_CUTS_OFF,
                false,
                firstYear);
    }

    private static FinanceAccount bankAccount(String name) {
        return setup.createAccount(
                        station.id(),
                        new AccountDraft(
                                holderId, name, AccountKind.BANK, "DE89 3704 0044 0532 0130 00", null, null, false),
                        new RestrictionAudience(
                                List.of(), List.of(), List.of(), List.of(keeper.id()), RestrictionMode.AND),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
    }

    private static StationMember member(MemberGroup group, String email, LocalDate joined) {
        var member = stationMemberRepo.create(
                station.id(), accountRepo.create(email, "Paula", "Period").id());
        stationMemberRepo.setJoinDate(member.id(), joined);
        memberGroupRepo.addMember(group.id(), member.id());
        return member;
    }

    private static FinanceDuesPlan only(FinanceDuesFee fee) {
        var found = plans.findPeriods(station.id(), List.of(fee.id()));
        assertEquals(1, found.size());
        return found.getFirst();
    }

    private static Set<Integer> yearsOf(FinanceDuesFee fee) {
        return plans.findPeriods(station.id(), List.of(fee.id())).stream()
                .map(FinanceDuesPlan::year)
                .collect(Collectors.toSet());
    }

    private static List<Integer> memberIdsOf(List<FinanceDuesEntry> entries) {
        return entries.stream().map(FinanceDuesEntry::memberId).toList();
    }

    private static FinanceDuesEntry entryOf(List<FinanceDuesEntry> entries, StationMember who) {
        return entries.stream()
                .filter(entry -> Integer.valueOf(who.id()).equals(entry.memberId()))
                .findFirst()
                .orElseThrow();
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static DomainEventHandler<DuesOwed> recorder() {
        return new DomainEventHandler<>() {
            @Override
            public Class<DuesOwed> eventType() {
                return DuesOwed.class;
            }

            @Override
            public void handle(DuesOwed event) {
                published.add(event);
            }
        };
    }
}
