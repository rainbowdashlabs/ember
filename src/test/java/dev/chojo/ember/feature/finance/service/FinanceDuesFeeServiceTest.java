/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.DuesFeeDraft;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPeriod;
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
import dev.chojo.ember.feature.members.entity.UserTag;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Standing fees: set up once on a target its bookkeepers keep, listed with the periods it opened to everyone reading
 * the target, changed for the next period only, archived and taken back into use. Dates are a month and a day every
 * year has, the due date never before the request date.
 */
class FinanceDuesFeeServiceTest extends RepositoryTestBase {
    private static FinanceDuesFeeService fees;
    private static FinanceDuesFeeGuards guards;
    private static FinanceDuesRepository plans;
    private static FinanceSetupService setup;

    private static Station station;
    private static Station elsewhere;
    private static Account keeperAccount;
    private static StationMember keeper;
    private static StationMember reader;
    private static StationMember outsider;
    private static StationMember adult;
    private static StationMember youth;
    private static MemberGroup youthGroup;
    private static UserTag helpers;
    private static int holderId;
    private static FinanceAccount account;
    private static FinanceCategory income;
    private static FinanceCategory gear;
    private static FinanceCategory foreign;

    @BeforeAll
    static void setup() {
        var accounts = new FinanceAccountRepository();
        var bookings = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var duesRepo = new FinanceDuesRepository();
        plans = duesRepo;
        var holders = new FinanceHolderRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver);
        var bookingService = new FinanceBookingService(
                bookings,
                accounts,
                categoryRepo,
                new FinanceInvoiceRepository(),
                duesRepo,
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        var dues = new FinanceDuesService(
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
                new DomainEventBus(Set.of()));
        var feeRepo = new FinanceDuesFeeRepository();
        fees = new FinanceDuesFeeService(feeRepo, duesRepo, dues, restrictionService, stationRepo);
        guards = new FinanceDuesFeeGuards(fees, feeRepo);
        setup = new FinanceSetupService(
                holders, accounts, bookings, restrictionService, mock(FinanceReceiptTemplates.class), financeChanges());
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookings,
                new FinanceInvoiceRepository(),
                duesRepo,
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());

        station = stationRepo.create("Finance Fee Station");
        elsewhere = stationRepo.create("Finance Fee Elsewhere");
        keeperAccount = accountRepo.create("fee-keeper@test.com", "Frida", "Keeper");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        reader = member("fee-reader@test.com", "Rolf");
        outsider = member("fee-outsider@test.com", "Otto");
        adult = member("fee-adult@test.com", "Anna");
        youth = member("fee-youth@test.com", "Yara");
        youthGroup = memberGroupRepo.create(station.id(), "Jugend");
        memberGroupRepo.addMember(youthGroup.id(), youth.id());
        helpers = userTagRepo.create(station.id(), "Helfer");
        userTagRepo.addMember(helpers.id(), adult.id());
        userTagRepo.addMember(helpers.id(), youth.id());
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        holderId = holder.id();
        account = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Girokonto", AccountKind.BANK, null, null, null, false),
                        only(keeper),
                        only(reader),
                        SYSTEM_ACTOR)
                .account();
        income = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        foreign = categories.create(elsewhere.id(), new CategoryDraft(null, "Fremd", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        accountRepo.delete(keeperAccount.id());
    }

    /**
     * A fee is set up with its rates, payers and join rule, listed with the period it opened to everyone reading its
     * account, and a change reaches the fee but leaves the opened period as it was. The lowest matching rate of a
     * group or tag decides what a member owes, the full amount where none matches.
     */
    @Test
    void aFeeIsListedWithItsPeriodsAndAChangeLeavesThemAlone() {
        var fee = fees.create(
                session(keeper),
                DuesTarget.own(account.id()),
                null,
                draft(
                        "Mitgliedsbeitrag",
                        6000L,
                        income.id(),
                        1,
                        15,
                        3,
                        31,
                        List.of(
                                FinanceDuesRate.group(youthGroup.id(), 2400L),
                                FinanceDuesRate.tag(helpers.id(), 3000L))));

        assertTrue(fee.active());
        assertEquals(account.id(), fee.accountId());
        assertEquals(income.id(), fee.categoryId());
        assertEquals(DuesJoinRule.JOINING_YEAR, fee.joinRule());
        assertTrue(fee.membersRaise());
        assertEquals(List.of(youthGroup.id()), fee.payers().groupIds());
        assertEquals(List.of(), fee.periods());
        assertEquals(6000L, owedBy(fee, keeper));
        assertEquals(3000L, owedBy(fee, adult));
        assertEquals(2400L, owedBy(fee, youth));

        int period = openPeriod(fee, 2027);
        var changed = fees.update(
                session(keeper),
                fee,
                draft("Beitrag", 7000L, income.id(), 2, 1, 4, 30, List.of(FinanceDuesRate.tag(helpers.id(), 2000L))));

        assertEquals("Beitrag", changed.name());
        assertEquals(7000L, changed.amountCents());
        assertEquals(4, changed.dueMonth());
        assertEquals(2000L, owedBy(changed, youth));
        assertEquals(7000L, owedBy(changed, keeper));
        var opened = plans.findPlan(station.id(), period).orElseThrow();
        assertEquals(6000L, opened.amountCents());
        assertEquals(LocalDate.of(2027, 3, 31), opened.dueOn());
        assertEquals(2, opened.rates().size());
        assertEquals(
                List.of(new FinanceDuesPeriod(period, 2027, LocalDate.of(2027, 3, 31), 1, 1, 0, 6000L, 0L)),
                changed.periods());
        assertTrue(idsOf(fees.fees(session(reader))).contains(fee.id()));
        assertEquals(changed, fees.details(guards.requireFee(session(reader), fee.id())));
        assertFalse(idsOf(fees.fees(session(outsider))).contains(fee.id()));
        assertRefused(FinanceRefusal.DUES_FEE_NOT_HERE, () -> guards.requireFee(session(outsider), fee.id()));
        assertRefused(FinanceRefusal.DUES_FEE_NOT_HERE, () -> guards.requireFee(session(keeper), fee.id() + 100_000));
    }

    /**
     * Archiving a fee stops it, keeps its periods and refuses changes until it is taken back into use; only its
     * bookkeepers do either.
     */
    @Test
    void anArchivedFeeKeepsItsPeriodsUntilItIsTakenBackIntoUse() {
        var fee = fees.create(
                session(keeper),
                DuesTarget.own(account.id()),
                null,
                draft("Archiv", 7000L, income.id(), 1, 1, 1, 31, List.of()));
        openPeriod(fee, 2028);

        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> fees.archive(session(reader), fee));
        var archived = fees.archive(session(keeper), fee);

        assertFalse(archived.active());
        assertEquals(1, archived.periods().size());
        assertRefused(
                FinanceRefusal.DUES_FEE_ARCHIVED,
                () -> fees.update(
                        session(keeper), archived, draft("Archiv", 7000L, income.id(), 1, 1, 1, 31, List.of())));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> fees.reactivate(session(reader), archived));
        var back = fees.reactivate(session(keeper), archived);
        assertTrue(back.active());
        assertEquals(1, back.periods().size());
    }

    /**
     * A fee that never opened a period is removed by its bookkeepers, with its rates and payers; one with a period
     * stays and is archived instead.
     */
    @Test
    void onlyAFeeWithoutPeriodsIsRemoved() {
        var unused = fees.create(
                session(keeper),
                DuesTarget.own(account.id()),
                null,
                draft("Leer", 7000L, income.id(), 1, 1, 1, 31, List.of(FinanceDuesRate.tag(helpers.id(), 100L))));
        var used = fees.create(
                session(keeper),
                DuesTarget.own(account.id()),
                null,
                draft("Belegt", 7000L, income.id(), 1, 1, 1, 31, List.of()));
        openPeriod(used, 2029);

        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> fees.delete(session(reader), unused));
        fees.delete(session(keeper), unused);
        assertRefused(FinanceRefusal.DUES_FEE_NOT_HERE, () -> guards.requireFee(session(keeper), unused.id()));
        assertRefused(FinanceRefusal.DUES_FEE_HAS_PERIODS, () -> fees.delete(session(keeper), used));
        assertEquals(
                1,
                fees.details(guards.requireFee(session(keeper), used.id()))
                        .periods()
                        .size());
    }

    /**
     * A fee goes only to a target its creator keeps the books of: not by a mere reader, not to a partner's account
     * the station does not reach, and not to an archived account, which an archived fee is not taken back to either.
     */
    @Test
    void aFeeGoesOnlyToATargetInReach() {
        var spare = setup.createAccount(
                        station.id(),
                        new AccountDraft(holderId, "Sparbuch", AccountKind.BANK, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var onSpare = fees.create(
                session(keeper),
                DuesTarget.own(spare.id()),
                null,
                draft("Spar", 7000L, income.id(), 1, 1, 1, 31, List.of()));
        var archivedFee = fees.archive(session(keeper), onSpare);
        setup.setArchived(spare.id(), true, SYSTEM_ACTOR);
        var plain = draft("Fern", 7000L, income.id(), 1, 1, 1, 31, List.of());

        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> fees.create(session(reader), DuesTarget.own(account.id()), null, plain));
        assertRefused(
                FinanceRefusal.SHARED_ACCOUNT_NOT_HERE,
                () -> fees.create(session(keeper), DuesTarget.of(null, 999_999), null, plain));
        assertRefused(
                FinanceRefusal.ACCOUNT_ARCHIVED,
                () -> fees.create(session(keeper), DuesTarget.own(spare.id()), null, plain));
        assertRefused(FinanceRefusal.ACCOUNT_ARCHIVED, () -> fees.reactivate(session(keeper), archivedFee));
    }

    /** Request and due dates are days every year has, so the 29th of February is out, and the due date comes last. */
    @Test
    void aFeeTakesOnlyDatesEveryYearHas() {
        var session = session(keeper);
        var target = DuesTarget.own(account.id());

        assertRefused(
                FinanceRefusal.DUES_FEE_DATE_INVALID,
                () -> fees.create(
                        session, target, null, draft("Schalttag", 7000L, income.id(), 2, 29, 3, 1, List.of())));
        assertRefused(
                FinanceRefusal.DUES_FEE_DATE_INVALID,
                () -> fees.create(session, target, null, draft("April", 7000L, income.id(), 1, 1, 4, 31, List.of())));
        assertRefused(
                FinanceRefusal.DUES_FEE_DATE_INVALID,
                () -> fees.create(session, target, null, draft("Monat", 7000L, income.id(), 13, 1, 13, 2, List.of())));
        assertRefused(
                FinanceRefusal.DUES_FEE_DATE_INVALID,
                () -> fees.create(session, target, null, draft("Null", 7000L, income.id(), 1, 0, 1, 2, List.of())));
        assertRefused(
                FinanceRefusal.DUES_FEE_DUE_BEFORE_REQUEST,
                () -> fees.create(
                        session, target, null, draft("Rückwärts", 7000L, income.id(), 3, 31, 3, 30, List.of())));
        var sameDay = fees.create(session, target, null, draft("Februar", 7000L, income.id(), 2, 28, 2, 28, List.of()));
        assertEquals(28, sameDay.dueDay());
    }

    /**
     * A fee books on an income category of the station and takes rates only for groups and tags of the station; it
     * needs a name, short enough for its periods to add the year, and an amount.
     */
    @Test
    void aFeeBooksOnAnIncomeCategoryOfTheStation() {
        var session = session(keeper);
        var target = DuesTarget.own(account.id());
        var foreignGroup = memberGroupRepo.create(elsewhere.id(), "Fremde");

        assertRefused(
                FinanceRefusal.CATEGORY_NOT_HERE,
                () -> fees.create(session, target, null, draft("Fremd", 7000L, foreign.id(), 1, 1, 1, 31, List.of())));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_DIRECTION,
                () -> fees.create(session, target, null, draft("Ausgabe", 7000L, gear.id(), 1, 1, 1, 31, List.of())));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_MISSING,
                () -> fees.create(session, target, null, draft("Ohne", 7000L, null, 1, 1, 1, 31, List.of())));
        assertRefused(
                FinanceRefusal.DUES_PEOPLE_ELSEWHERE,
                () -> fees.create(
                        session,
                        target,
                        null,
                        draft(
                                "Fremde",
                                7000L,
                                income.id(),
                                1,
                                1,
                                1,
                                31,
                                List.of(FinanceDuesRate.group(foreignGroup.id(), 100L)))));
        assertRefused(
                FinanceRefusal.FINANCE_TEXT_TOO_LONG,
                () -> fees.create(
                        session, target, null, draft("x".repeat(96), 7000L, income.id(), 1, 1, 1, 31, List.of())));
        assertEquals(
                95,
                fees.create(session, target, null, draft("y".repeat(95), 7000L, income.id(), 1, 1, 1, 31, List.of()))
                        .name()
                        .length());
        assertRefused(
                FinanceRefusal.DUES_NAME_MISSING,
                () -> fees.create(session, target, null, draft(" ", 7000L, income.id(), 1, 1, 1, 31, List.of())));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE,
                () -> fees.create(
                        session,
                        target,
                        null,
                        new DuesFeeDraft(income.id(), "Null", 0, 1, 1, 1, 31, null, null, null, false)));
    }

    private static DuesFeeDraft draft(
            String name,
            long amount,
            Integer categoryId,
            int requestMonth,
            int requestDay,
            int dueMonth,
            int dueDay,
            List<FinanceDuesRate> rates) {
        return new DuesFeeDraft(
                categoryId,
                name,
                amount,
                requestMonth,
                requestDay,
                dueMonth,
                dueDay,
                rates,
                new RestrictionAudience(List.of(), List.of(youthGroup.id()), List.of(), List.of(), RestrictionMode.OR),
                DuesJoinRule.JOINING_YEAR,
                true);
    }

    /** Opens a period of a fee by hand, as the yearly opening will: a plan naming the fee, with one member owing. */
    private static int openPeriod(FinanceDuesFee fee, int year) {
        var due = LocalDate.of(year, fee.dueMonth(), fee.dueDay());
        int plan = plans.createPlan(
                station.id(),
                fee.accountId(),
                fee.categoryId(),
                fee.name() + " " + year,
                year,
                fee.amountCents(),
                due,
                keeper.id());
        plans.setRates(plan, fee.rates());
        plans.setFee(plan, fee.id());
        plans.createEntry(plan, adult.id(), "Anna", fee.amountCents()).orElseThrow();
        return plan;
    }

    private static long owedBy(FinanceDuesFee fee, StationMember who) {
        var member = restrictionService.memberOf(who.id()).orElseThrow();
        return fee.amountFor(member.groupIds(), member.tagIds());
    }

    private static List<Integer> idsOf(List<FinanceDuesFee> list) {
        return list.stream().map(FinanceDuesFee::id).toList();
    }

    private static StationMember member(String email, String firstName) {
        return stationMemberRepo.create(
                station.id(), accountRepo.create(email, firstName, "Fee").id());
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static RestrictionAudience only(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }
}
