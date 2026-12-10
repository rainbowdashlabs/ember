/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingAction;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Funds of an account: an account starts with one fund that takes its bookings and opening balance, every booking
 * belongs to one fund, a fund's own people read and book that fund only, transfers move money between funds of one
 * account, and only whoever keeps the books of the whole account moves bookings between funds of an open year.
 */
class FinanceFundServiceTest extends RepositoryTestBase {
    private static final LocalDate DAY = LocalDate.of(2026, 3, 10);
    private static final FinanceBookingRepository bookingRepo = new FinanceBookingRepository();
    private static final FinanceAccountRepository financeAccounts = new FinanceAccountRepository();
    private static final FinanceFundRepository fundRepo = new FinanceFundRepository();
    private static FinanceBookingService bookings;
    private static FinanceBookingGuards guards;
    private static FinanceAccessService access;
    private static FinanceSetupService setup;
    private static FinanceFundService funds;

    private static Station station;
    private static Account keeperAccount;
    private static Account youthAccount;
    private static Account readerAccount;
    private static StationMember keeper;
    private static StationMember youthKeeper;
    private static StationMember youthReader;
    private static FinanceHolder association;
    private static FinanceHolder youth;
    private static FinanceCategory donations;

    @BeforeAll
    static void setup() {
        access = new FinanceAccessService(financeAccounts, fundRepo, restrictionService, new FinanceBudgetRepository());
        var categoryRepo = new FinanceCategoryRepository();
        bookings = new FinanceBookingService(
                bookingRepo,
                financeAccounts,
                categoryRepo,
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                access,
                new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver),
                fundRepo,
                stationRepo);
        guards = new FinanceBookingGuards(
                access, new FinanceBookingRepository(), new FinanceAccountRepository(), new FinanceFundRepository());
        var holders = new FinanceHolderRepository();
        setup = new FinanceSetupService(
                holders,
                financeAccounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        funds = new FinanceFundService(
                fundRepo, financeAccounts, holders, bookingRepo, access, restrictionService, financeChanges());
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Fund Station");
        keeperAccount = accountRepo.create("fund-keeper@test.com", "Kurt", "Keeper");
        youthAccount = accountRepo.create("fund-youth@test.com", "Jana", "Youth");
        readerAccount = accountRepo.create("fund-reader@test.com", "Rolf", "Reader");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        youthKeeper = stationMemberRepo.create(station.id(), youthAccount.id());
        youthReader = stationMemberRepo.create(station.id(), readerAccount.id());
        association = setup.createHolder(
                station.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        youth = setup.createHolder(
                station.id(),
                new HolderDraft("Jugendfeuerwehr", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        donations = categories.create(station.id(), new CategoryDraft(null, "Spenden", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(youthAccount.id());
        accountRepo.delete(readerAccount.id());
    }

    /**
     * An account starts with one fund named after it and held by its holder, whose opening balance is the account's and
     * which takes its bookings; adding a fund needs nothing before it, a booking naming no fund still lands in the
     * first, and a share given to the new fund comes out of the first fund, so the account's opening stays.
     */
    @Test
    void anAccountStartsWithOneFundHoldingItsBookings() {
        var giro = newAccount("Giro Start");
        var whole = guards.requireAccount(session(keeper), giro.id());
        bookings.setOpening(whole, LocalDate.of(2026, 1, 1), 50_000L, SYSTEM_ACTOR);
        var before = bookings.create(session(keeper), whole, income(DAY, 1_000, null));

        var started = fundRepo.findByAccount(giro.id());
        assertEquals(1, started.size());
        var first = started.getFirst();
        var second = funds.create(
                        giro, new FundDraft("Jugendfeuerwehr", youth.id(), 20_000L), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();
        var after = bookings.create(session(keeper), whole, income(DAY, 300, null));

        assertEquals(association.id(), first.holderId());
        assertEquals("Giro Start", first.name());
        assertEquals(50_000, first.openingBalanceCents());
        assertEquals(first.id(), bookingRepo.findById(before.id()).orElseThrow().fundId());
        assertEquals(first.id(), after.fundId());
        assertEquals(50_000, financeAccounts.openingOf(giro.id()).balanceCents());
        assertEquals(30_000, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());
        assertEquals(51_300, bookings.summary(whole, 2026).closingCents());
        assertEquals(
                20_000,
                bookings.summary(guards.requireAccount(session(keeper), giro.id(), second.id()), 2026)
                        .closingCents());
        assertRefused(FinanceRefusal.HOLDER_STILL_HOLDS_ACCOUNTS, () -> setup.deleteHolder(youth.id(), SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.FUND_NAME_INVALID,
                () -> funds.create(
                        giro, new FundDraft("jugendfeuerwehr", youth.id(), null), nobody(), nobody(), SYSTEM_ACTOR));
        assertRefused(FinanceRefusal.FUND_IN_USE, () -> funds.setArchived(first, true, SYSTEM_ACTOR));
        assertRefused(FinanceRefusal.FUND_IN_USE, () -> funds.delete(first, SYSTEM_ACTOR));
    }

    /**
     * A fund's own bookkeeper books on that fund and reads its bookings and balance only; another fund and the whole
     * account stay closed, and a fund of another account is refused.
     */
    @Test
    void aFundsPeopleKeepThatFundOnly() {
        var giro = newAccount("Giro People");
        var other = newAccount("Giro Other");
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        var youthFund = funds.create(
                        giro,
                        new FundDraft("Jugend", youth.id(), null),
                        only(youthKeeper),
                        only(youthReader),
                        SYSTEM_ACTOR)
                .fund();
        var whole = guards.requireAccount(session(keeper), giro.id());
        bookings.create(session(keeper), whole, income(DAY, 500, first.id()));

        var own = guards.requireBookkeeper(session(youthKeeper), giro.id(), youthFund.id());
        var booked = bookings.create(session(youthKeeper), own, income(DAY, 200, null));
        var read = guards.requireAccount(session(youthReader), giro.id(), youthFund.id());

        assertEquals(youthFund.id(), booked.fundId());
        assertEquals(AccountAccess.VIEWER, read.access());
        assertEquals(List.of(booked.id()), idsOf(bookings.bookings(session(youthReader), read, 2026)));
        assertEquals(200, bookings.summary(read, 2026).closingCents());
        assertEquals(
                List.of(youthFund.id()),
                access.readableFunds(session(youthReader)).stream()
                        .map(fund -> fund.fund().id())
                        .toList());
        assertRefused(FinanceRefusal.ACCOUNT_NOT_HERE, () -> guards.requireAccount(session(youthReader), giro.id()));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> guards.requireAccount(session(youthReader), giro.id(), first.id()));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> bookings.create(session(youthKeeper), own, income(DAY, 1, first.id())));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> guards.requireBookkeeper(session(youthReader), giro.id(), youthFund.id()));
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> bookings.create(
                        session(keeper),
                        guards.requireAccount(session(keeper), other.id()),
                        income(DAY, 1, youthFund.id())));
        funds.setArchived(youthFund, true, SYSTEM_ACTOR);
        assertRefused(
                FinanceRefusal.FUND_ARCHIVED,
                () -> bookings.create(session(keeper), whole, income(DAY, 1, youthFund.id())));
    }

    /** A transfer moves money between two funds of one account, which leaves the account's balance as it is. */
    @Test
    void aTransferMovesMoneyBetweenFunds() {
        var giro = newAccount("Giro Transfer");
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        var youthFund = funds.create(giro, new FundDraft("Jugend", youth.id(), null), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();
        var whole = guards.requireAccount(session(keeper), giro.id());
        bookings.create(session(keeper), whole, income(DAY, 1_000, null));

        var pair = bookings.transfer(
                session(keeper),
                new TransferDraft(giro.id(), giro.id(), DAY, 400, "Zuschuss", first.id(), youthFund.id()));

        assertEquals(first.id(), pair.getFirst().fundId());
        assertEquals(youthFund.id(), pair.getLast().fundId());
        assertEquals(1_000, bookings.summary(whole, 2026).closingCents());
        assertEquals(
                400,
                bookings.summary(guards.requireAccount(session(keeper), giro.id(), youthFund.id()), 2026)
                        .closingCents());
        assertRefused(
                FinanceRefusal.TRANSFER_SAME_ACCOUNT,
                () -> bookings.transfer(
                        session(keeper),
                        new TransferDraft(giro.id(), giro.id(), DAY, 1, null, first.id(), first.id())));
    }

    /**
     * A keeper of one fund on each of two accounts moves money from one to the other, and the change log names them on
     * both halves. Another fund of the target account, or an account where they keep no fund, is refused as out of
     * their reach.
     */
    @Test
    void aFundKeeperTransfersBetweenTheFundsTheyKeepOnTwoAccounts() {
        var source = newAccount("Giro Quelle");
        var target = newAccount("Giro Ziel");
        var unkept = newAccount("Giro Fremd");
        var x = funds.create(
                        source, new FundDraft("Jugend X", youth.id(), null), only(youthKeeper), nobody(), SYSTEM_ACTOR)
                .fund();
        var y = funds.create(
                        target, new FundDraft("Jugend Y", youth.id(), null), only(youthKeeper), nobody(), SYSTEM_ACTOR)
                .fund();
        var y2 = funds.create(target, new FundDraft("Lager Y2", youth.id(), null), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();
        var fundKeeper = session(youthKeeper);
        bookings.create(fundKeeper, guards.requireAccount(fundKeeper, source.id(), x.id()), income(DAY, 1_000, x.id()));

        var pair = bookings.transfer(
                fundKeeper, new TransferDraft(source.id(), target.id(), DAY, 300, "Zuschuss", x.id(), y.id()));

        assertEquals(x.id(), pair.getFirst().fundId());
        assertEquals(y.id(), pair.getLast().fundId());
        var changes = new FinanceChangeRepository();
        for (var half : pair) {
            var created = changes.ofSubject(station.id(), ChangeSubject.BOOKING, half.id()).stream()
                    .filter(change -> change.action() == ChangeAction.CREATED)
                    .findFirst()
                    .orElseThrow();
            assertEquals(ChangeActorKind.MEMBER, created.actorKind());
            assertEquals(ChangeLogAssertions.actorName(fundKeeper), created.actorName());
        }
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> bookings.transfer(
                        fundKeeper, new TransferDraft(source.id(), target.id(), DAY, 100, null, x.id(), y2.id())));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> bookings.transfer(
                        fundKeeper, new TransferDraft(source.id(), unkept.id(), DAY, 100, null, x.id(), null)));
    }

    /**
     * Whoever keeps the books of the whole account moves bookings between funds; the people of a fund do not, and a
     * booking of a closed year stays where it is.
     */
    @Test
    void bookingsMoveBetweenFundsOfAnOpenYear() {
        var giro = newAccount("Giro Move");
        var youthFund = funds.create(
                        giro, new FundDraft("Jugend", youth.id(), null), only(youthKeeper), nobody(), SYSTEM_ACTOR)
                .fund();
        var whole = guards.requireAccount(session(keeper), giro.id());
        var booking = bookings.create(session(keeper), whole, income(DAY, 700, null));
        var old = bookings.create(session(keeper), whole, income(LocalDate.of(2025, 5, 1), 50, null));

        assertRefused(
                FinanceRefusal.FUND_MOVE_REFUSED,
                () -> funds.moveBookings(session(youthKeeper), giro.id(), youthFund.id(), List.of(booking.id())));
        int moved = funds.moveBookings(session(keeper), giro.id(), youthFund.id(), List.of(booking.id()));
        bookingRepo.close(giro.id(), 2025, null);

        assertEquals(1, moved);
        assertEquals(
                youthFund.id(), bookingRepo.findById(booking.id()).orElseThrow().fundId());
        assertRefused(
                FinanceRefusal.FUND_MOVE_REFUSED,
                () -> funds.moveBookings(session(keeper), giro.id(), youthFund.id(), List.of(old.id())));

        var dues = new FinanceDuesRepository();
        int plan =
                dues.createPlan(station.id(), giro.id(), donations.id(), "Beitrag Move", 2026, 700, DAY, keeper.id());
        int entry = dues.createEntry(plan, keeper.id(), "Kai Kasse", 700).orElseThrow();
        var paying = bookings.create(session(keeper), whole, income(DAY, 700, null));
        var claims = new FinanceClaimRepository();
        claims.addPayment(
                paying.id(), claims.findByDuesEntry(entry).orElseThrow().id());
        assertRefused(
                FinanceRefusal.BOOKING_PAYS_CLAIM,
                () -> funds.moveBookings(session(keeper), giro.id(), youthFund.id(), List.of(paying.id())));
    }

    /** A booking naming no fund on an account with one fund lands in that fund, and another fund is added right away. */
    @Test
    void anAccountWithOneFundBooksIntoItAndTakesAnother() {
        var cash = newAccount("Cash Plain");
        var whole = guards.requireAccount(session(keeper), cash.id());
        var only = fundRepo.findByAccount(cash.id()).getFirst();

        assertEquals(
                only.id(),
                bookings.create(session(keeper), whole, income(DAY, 10, null)).fundId());
        var added = funds.create(cash, new FundDraft("Jugend", youth.id(), null), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();
        assertEquals(
                List.of(only.id(), added.id()),
                fundRepo.findByAccount(cash.id()).stream()
                        .map(fund -> fund.id())
                        .toList());
    }

    /**
     * A fund with bookings stays, a share is not dropped once a year is closed, a holder of another station is refused,
     * and moving refuses an archived target, a booking of another account and one half of a transfer between funds.
     */
    @Test
    void fundsAndMovesAreChecked() {
        var giro = newAccount("Giro Checked");
        var other = newAccount("Giro Elsewhere");
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        bookings.setOpening(guards.requireAccount(session(keeper), giro.id()), null, 5_000L, SYSTEM_ACTOR);
        var youthFund = funds.create(giro, new FundDraft("Jugend", youth.id(), null), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();
        var spare = funds.create(
                        giro, new FundDraft("Rücklage", association.id(), 3_000L), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();
        var whole = guards.requireAccount(session(keeper), giro.id());
        var booked = bookings.create(session(keeper), whole, income(DAY, 100, youthFund.id()));
        var foreign = bookings.create(
                session(keeper), guards.requireAccount(session(keeper), other.id()), income(DAY, 100, null));
        var pair = bookings.transfer(
                session(keeper), new TransferDraft(giro.id(), giro.id(), DAY, 50, null, first.id(), youthFund.id()));
        var elsewhere = stationRepo.create("Finance Fund Elsewhere");
        var strange = setup.createHolder(
                elsewhere.id(),
                new HolderDraft("Fremd", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);

        assertRefused(FinanceRefusal.FUND_IN_USE, () -> funds.delete(youthFund, SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.HOLDER_NOT_HERE,
                () -> funds.create(giro, new FundDraft("Fremd", strange.id(), null), nobody(), nobody(), SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.BOOKING_NOT_HERE,
                () -> funds.moveBookings(session(keeper), giro.id(), first.id(), List.of(foreign.id())));
        assertRefused(
                FinanceRefusal.FUND_MOVE_REFUSED,
                () -> funds.moveBookings(
                        session(keeper),
                        giro.id(),
                        first.id(),
                        List.of(pair.getLast().id())));
        funds.setArchived(spare, true, SYSTEM_ACTOR);
        assertRefused(
                FinanceRefusal.FUND_ARCHIVED,
                () -> funds.moveBookings(session(keeper), giro.id(), spare.id(), List.of(booked.id())));
        bookingRepo.close(giro.id(), 2025, null);
        assertRefused(FinanceRefusal.OPENING_AFTER_BOOKINGS, () -> funds.delete(spare, SYSTEM_ACTOR));
        stationRepo.delete(elsewhere.id());
    }

    /**
     * Whoever keeps one fund changes and removes bookings of that fund only and reads no booking of another fund; a
     * fund of an account the caller does not read is answered as an account that is not there.
     */
    @Test
    void aFundsPeopleReachTheirOwnBookingsOnly() {
        var giro = newAccount("Giro Reach");
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        var youthFund = funds.create(
                        giro,
                        new FundDraft("Jugend", youth.id(), null),
                        only(youthKeeper),
                        only(youthReader),
                        SYSTEM_ACTOR)
                .fund();
        var whole = guards.requireAccount(session(keeper), giro.id());
        var theirs = bookings.create(session(keeper), whole, income(DAY, 100, youthFund.id()));
        var others = bookings.create(session(keeper), whole, income(DAY, 100, first.id()));

        assertEquals(
                theirs.id(),
                guards.requireBooking(session(youthReader), theirs.id()).id());
        assertRefused(FinanceRefusal.BOOKING_NOT_HERE, () -> guards.requireBooking(session(youthReader), others.id()));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> bookings.update(session(youthKeeper), others, income(DAY, 200, null)));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_HERE, () -> bookings.delete(session(youthKeeper), others));
        assertEquals(
                300,
                bookings.update(session(youthKeeper), theirs, income(DAY, 300, null))
                        .amountCents());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> guards.requireAccount(
                        session(youthReader), newAccount("Giro Closed").id(), first.id()));
    }

    /**
     * Changing a share moves the difference between the fund and the first fund, so the account's opening stays: a
     * larger share leaves the first fund, a smaller one returns to it, more than the first fund holds is refused, and a
     * closed year keeps every share. Changing the first fund's own share changes the account's opening instead, and a
     * fund with a negative share is removed whatever the first fund holds by then.
     */
    @Test
    void changingAShareMovesTheDifferenceToTheFirstFund() {
        var giro = newAccount("Giro Shares");
        var whole = guards.requireAccount(session(keeper), giro.id());
        bookings.setOpening(whole, null, 10_000L, SYSTEM_ACTOR);
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        var youthFund = funds.create(
                        giro, new FundDraft("Jugend", youth.id(), 1_000L), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();

        funds.update(youthFund, new FundDraft("Jugend", youth.id(), 4_000L), nobody(), nobody(), SYSTEM_ACTOR);
        assertEquals(6_000, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());
        assertEquals(10_000, financeAccounts.openingOf(giro.id()).balanceCents());
        funds.update(youthFund, new FundDraft("Jugend", youth.id(), 2_500L), nobody(), nobody(), SYSTEM_ACTOR);
        assertEquals(7_500, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());
        assertRefused(
                FinanceRefusal.FUND_SHARE_BEYOND_FIRST,
                () -> funds.update(
                        youthFund, new FundDraft("Jugend", youth.id(), 10_001L), nobody(), nobody(), SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> funds.update(
                        youthFund,
                        new FundDraft("Jugend", youth.id(), Long.MIN_VALUE),
                        nobody(),
                        nobody(),
                        SYSTEM_ACTOR));

        funds.update(
                fundRepo.findById(first.id()).orElseThrow(),
                new FundDraft(first.name(), association.id(), 8_000L),
                nobody(),
                nobody(),
                SYSTEM_ACTOR);
        assertEquals(2_500, fundRepo.findById(youthFund.id()).orElseThrow().openingBalanceCents());
        assertEquals(10_500, financeAccounts.openingOf(giro.id()).balanceCents());

        var minus = funds.create(giro, new FundDraft("Minus", youth.id(), -500L), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();
        assertEquals(8_500, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());
        funds.update(
                fundRepo.findById(first.id()).orElseThrow(),
                new FundDraft(first.name(), association.id(), 0L),
                nobody(),
                nobody(),
                SYSTEM_ACTOR);
        funds.delete(minus, SYSTEM_ACTOR);
        assertEquals(-500, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());

        bookingRepo.close(giro.id(), 2025, null);
        assertRefused(
                FinanceRefusal.OPENING_AFTER_BOOKINGS,
                () -> funds.update(
                        youthFund, new FundDraft("Jugend", youth.id(), 100L), nobody(), nobody(), SYSTEM_ACTOR));
        assertEquals(-500, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());
    }

    /**
     * On an account with several funds the account's opening stays as entered: a share given to another fund comes out
     * of the first fund, more than it holds is refused, and removing the fund gives the share back. A reader of the whole
     * account who keeps one fund's books finds that fund among their funds.
     */
    @Test
    void theFirstFundGivesUpTheShareOfAnother() {
        var giro = setup.createAccount(
                        station.id(),
                        new AccountDraft(association.id(), "Giro Opening", AccountKind.BANK, null, null, null, false),
                        only(keeper),
                        only(youthKeeper),
                        SYSTEM_ACTOR)
                .account();
        var whole = guards.requireAccount(session(keeper), giro.id());
        bookings.setOpening(whole, LocalDate.of(2026, 1, 1), 99_999L, SYSTEM_ACTOR);
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        var youthFund = funds.create(
                        giro, new FundDraft("Jugend", youth.id(), 1_500L), only(youthKeeper), nobody(), SYSTEM_ACTOR)
                .fund();

        var opening = financeAccounts.openingOf(giro.id());
        assertEquals(99_999, opening.balanceCents());
        assertEquals(LocalDate.of(2026, 1, 1), opening.openingOn());
        assertEquals(98_499, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());
        assertRefused(
                FinanceRefusal.FUND_SHARE_BEYOND_FIRST,
                () -> funds.create(
                        giro, new FundDraft("Zu viel", youth.id(), 98_500L), nobody(), nobody(), SYSTEM_ACTOR));
        assertEquals(
                List.of(youthFund.id()),
                access.readableFunds(session(youthKeeper)).stream()
                        .filter(fund -> fund.account().id() == giro.id())
                        .map(fund -> fund.fund().id())
                        .toList());

        funds.delete(youthFund, SYSTEM_ACTOR);
        assertEquals(99_999, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());
        assertEquals(99_999, financeAccounts.openingOf(giro.id()).balanceCents());
    }

    /**
     * An opening on an account with several funds gives the first fund what the other funds do not hold and records
     * that change of the first fund, keeps the balance when only the day is set, and refuses a balance below the other
     * funds' shares.
     */
    @Test
    void anOpeningWithSeveralFundsLeavesTheRestToTheFirstFund() {
        var giro = newAccount("Giro Opening Funds");
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        var whole = guards.requireAccount(session(keeper), giro.id());
        bookings.setOpening(whole, null, 5_000L, SYSTEM_ACTOR);
        var youthFund = funds.create(
                        giro, new FundDraft("Jugend", youth.id(), 1_500L), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();

        var opening = bookings.setOpening(whole, LocalDate.of(2026, 1, 1), 10_000L, SYSTEM_ACTOR);
        assertEquals(10_000, opening.balanceCents());
        assertEquals(8_500, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());
        assertEquals(1_500, fundRepo.findById(youthFund.id()).orElseThrow().openingBalanceCents());
        assertEquals(
                List.of(8_500),
                new FinanceChangeRepository()
                        .ofSubject(station.id(), ChangeSubject.FUND, first.id()).stream()
                                .filter(change -> change.action() == ChangeAction.CHANGED)
                                .map(change ->
                                        Objects.requireNonNull(change.after()).get("openingCents"))
                                .limit(1)
                                .toList());

        var moved = bookings.setOpening(whole, LocalDate.of(2026, 2, 1), null, SYSTEM_ACTOR);
        assertEquals(LocalDate.of(2026, 2, 1), moved.openingOn());
        assertEquals(10_000, moved.balanceCents());
        assertEquals(8_500, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());

        assertRefused(
                FinanceRefusal.FUND_SHARE_BEYOND_FIRST,
                () -> bookings.setOpening(whole, LocalDate.of(2026, 2, 1), 1_000L, SYSTEM_ACTOR));
        assertEquals(10_000, financeAccounts.openingOf(giro.id()).balanceCents());
        assertEquals(8_500, fundRepo.findById(first.id()).orElseThrow().openingBalanceCents());
    }

    /** An account with a single fund may open overdrawn: that fund holds the whole balance, below zero included. */
    @Test
    void aSingleFundMayOpenOverdrawn() {
        var giro = newAccount("Giro Overdrawn");
        var only = fundRepo.findByAccount(giro.id()).getFirst();

        var opening = bookings.setOpening(
                guards.requireAccount(session(keeper), giro.id()), LocalDate.of(2026, 1, 1), -2_500L, SYSTEM_ACTOR);

        assertEquals(-2_500, opening.balanceCents());
        assertEquals(-2_500, fundRepo.findById(only.id()).orElseThrow().openingBalanceCents());
    }

    /**
     * Moving a booking is offered to whoever keeps the books of the whole account while another fund is in use, never
     * on an account with one fund, and never to whoever keeps the books of one fund only.
     */
    @Test
    void movingIsOfferedToWholeKeepersWithAnotherFund() {
        var giro = newAccount("Giro Move Actions");
        var whole = guards.requireAccount(session(keeper), giro.id());
        var booked = bookings.create(session(keeper), whole, income(DAY, 100, null));
        assertFalse(lineOf(bookings.bookings(session(keeper), whole, DAY.getYear()), booked)
                .actions()
                .contains(BookingAction.MOVE));

        var youthFund = funds.create(
                        giro, new FundDraft("Jugend", youth.id(), null), only(youthKeeper), nobody(), SYSTEM_ACTOR)
                .fund();
        assertTrue(lineOf(bookings.bookings(session(keeper), whole, DAY.getYear()), booked)
                .actions()
                .contains(BookingAction.MOVE));

        var onYouth = bookings.create(session(keeper), whole, income(DAY, 100, youthFund.id()));
        var fundOnly = guards.requireAccount(session(youthKeeper), giro.id(), youthFund.id());
        assertEquals(
                List.of(BookingAction.EDIT, BookingAction.DELETE),
                lineOf(bookings.bookings(session(youthKeeper), fundOnly, DAY.getYear()), onYouth)
                        .actions());
        assertRefused(
                FinanceRefusal.FUND_MOVE_REFUSED,
                () -> funds.moveBookings(session(youthKeeper), giro.id(), youthFund.id(), List.of(onYouth.id())));
    }

    private static BookingLine lineOf(List<BookingLine> lines, FinanceBooking booking) {
        return lines.stream()
                .filter(line -> line.booking().id() == booking.id())
                .findFirst()
                .orElseThrow();
    }

    private static List<Integer> idsOf(List<BookingLine> lines) {
        return lines.stream().map(line -> line.booking().id()).toList();
    }

    private static FinanceAccount newAccount(String name) {
        return setup.createAccount(
                        station.id(),
                        new AccountDraft(association.id(), name, AccountKind.BANK, null, null, null, false),
                        only(keeper),
                        nobody(),
                        SYSTEM_ACTOR)
                .account();
    }

    private static BookingDraft income(LocalDate day, long cents, Integer fundId) {
        return new BookingDraft(day, cents, donations.id(), null, null, null, null, fundId);
    }

    private static StationSession session(StationMember member) {
        return stationSession(member);
    }

    private static RestrictionAudience nobody() {
        return RestrictionAudience.empty();
    }

    private static RestrictionAudience only(StationMember... members) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                Arrays.stream(members).map(StationMember::id).toList(),
                RestrictionMode.OR);
    }
}
