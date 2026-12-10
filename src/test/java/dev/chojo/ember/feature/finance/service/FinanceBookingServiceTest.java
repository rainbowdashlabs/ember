/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingAction;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Booking on accounts, transfers between them, balances and the closed-year lock. */
class FinanceBookingServiceTest extends RepositoryTestBase {
    private static final LocalDate DAY = LocalDate.of(2026, 3, 10);
    private static final FinanceBookingRepository bookingRepo = new FinanceBookingRepository();
    private static final FinanceAccountRepository financeAccounts = new FinanceAccountRepository();
    private static final FinanceCategoryRepository categoryRepo = new FinanceCategoryRepository();
    private static FinanceBookingService bookings;
    private static FinanceBookingGuards guards;
    private static FinanceSetupService setup;
    private static FinanceCategoryService categories;
    private static FinanceAddressBookRepository addressBook;

    private static Station station;
    private static Station otherStation;
    private static Account keeperAccount;
    private static Account viewerAccount;
    private static Account outsiderAccount;
    private static StationMember keeper;
    private static StationMember viewer;
    private static StationMember outsider;
    private static StationMember foreigner;
    private static FinanceHolder holder;
    private static FinanceCategory dues;
    private static FinanceCategory gear;

    @BeforeAll
    static void setup() {
        var access = new FinanceAccessService(
                financeAccounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        addressBook = new FinanceAddressBookRepository();
        bookings = new FinanceBookingService(
                bookingRepo,
                financeAccounts,
                categoryRepo,
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                access,
                new PayeeNames(addressBook, stationMemberRepo, memberNameResolver),
                new FinanceFundRepository(),
                stationRepo);
        guards = new FinanceBookingGuards(
                access, new FinanceBookingRepository(), new FinanceAccountRepository(), new FinanceFundRepository());
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                financeAccounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Booking Station");
        otherStation = stationRepo.create("Finance Booking Other");
        keeperAccount = accountRepo.create("booking-keeper@test.com", "Kurt", "Keeper");
        viewerAccount = accountRepo.create("booking-viewer@test.com", "Vanessa", "Viewer");
        outsiderAccount = accountRepo.create("booking-outsider@test.com", "Olga", "Outsider");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        viewer = stationMemberRepo.create(station.id(), viewerAccount.id());
        outsider = stationMemberRepo.create(station.id(), outsiderAccount.id());
        foreigner = stationMemberRepo.create(otherStation.id(), outsiderAccount.id());
        holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        dues = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(viewerAccount.id());
        accountRepo.delete(outsiderAccount.id());
    }

    /** Bookings are numbered per account and year, numbers are never handed out twice, and the summary adds up. */
    @Test
    void bookingsAreNumberedAndSummed() {
        var cash = newAccount("Numbered");
        var account = readable(keeper, cash);
        bookings.setOpening(account, LocalDate.of(2026, 1, 1), 10_000L, SYSTEM_ACTOR);
        var first = bookings.create(session(keeper), account, income(DAY, 5_000));
        var second = bookings.create(
                session(keeper),
                account,
                new BookingDraft(DAY.plusDays(1), -2_000, gear.id(), null, null, " Händler ", " Stiefel "));

        assertEquals(first.number() + 1, second.number());
        assertEquals("Händler", second.counterpartyName());
        assertEquals("Stiefel", second.purpose());
        var summary = bookings.summary(account, 2026);
        assertEquals(10_000, summary.openingCents());
        assertEquals(10_000, summary.openingBalanceCents());
        assertEquals(LocalDate.of(2026, 1, 1), summary.openingOn());
        assertEquals(5_000, summary.incomeCents());
        assertEquals(2_000, summary.expenseCents());
        assertEquals(13_000, summary.closingCents());
        assertEquals(13_000, summary.balanceCents());
        assertEquals(0, bookings.summary(account, 2025).openingCents());
        assertEquals(
                List.of(first.id(), second.id()),
                bookings.bookings(session(keeper), account, 2026).stream()
                        .map(line -> line.booking().id())
                        .toList());

        bookings.delete(session(keeper), second);
        var third = bookings.create(session(keeper), account, income(DAY, 1));
        assertEquals(second.number() + 1, third.number());
    }

    /** A booking ahead of today counts in its year, not in today's balance. */
    @Test
    void aFutureBookingIsNotInTodaysBalance() {
        var account = readable(keeper, newAccount("Future"));
        int nextYear = LocalDate.now().getYear() + 1;
        bookings.create(session(keeper), account, income(LocalDate.of(nextYear, 6, 1), 400));

        assertEquals(0, bookings.summary(account, nextYear - 1).balanceCents());
        assertEquals(400, bookings.summary(account, nextYear).closingCents());
    }

    /**
     * Amounts, days, categories, payees and purposes are checked; a booking keeps a category archived after it was
     * booked when it is saved unchanged.
     */
    @Test
    void bookingsAreChecked() {
        var account = readable(keeper, newAccount("Checked"));
        var keeperSession = session(keeper);
        var foreignCategory =
                categories.create(otherStation.id(), new CategoryDraft(null, "Fremd", CategoryDirection.INCOME));
        var foreignEntry =
                addressBook.create(otherStation.id(), new CounterpartyDraft("Fremd", null, null, null, null, null));

        assertRefused(
                FinanceRefusal.BOOKING_AMOUNT_ZERO, () -> bookings.create(keeperSession, account, income(DAY, 0)));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> bookings.create(keeperSession, account, income(DAY, 100_000_000_000L)));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> bookings.create(
                        keeperSession,
                        account,
                        new BookingDraft(DAY, Long.MIN_VALUE, gear.id(), null, null, null, null)));
        assertRefused(
                FinanceRefusal.BOOKING_DATE_MISSING, () -> bookings.create(keeperSession, account, income(null, 1)));
        assertRefused(
                FinanceRefusal.BOOKING_DATE_OUT_OF_RANGE,
                () -> bookings.create(keeperSession, account, income(LocalDate.of(3000, 1, 1), 1)));
        assertRefused(FinanceRefusal.FINANCIAL_YEAR_INVALID, () -> bookings.summary(account, 1_000_000_000));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_MISSING,
                () -> bookings.create(keeperSession, account, new BookingDraft(DAY, 1, null, null, null, null, null)));
        assertRefused(
                FinanceRefusal.CATEGORY_NOT_HERE,
                () -> bookings.create(
                        keeperSession,
                        account,
                        new BookingDraft(DAY, 1, foreignCategory.id(), null, null, null, null)));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_DIRECTION,
                () -> bookings.create(
                        keeperSession, account, new BookingDraft(DAY, 1, gear.id(), null, null, null, null)));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_DIRECTION,
                () -> bookings.create(
                        keeperSession, account, new BookingDraft(DAY, -1, dues.id(), null, null, null, null)));
        assertRefused(
                FinanceRefusal.BOOKING_TWO_PAYEES,
                () -> bookings.create(
                        keeperSession, account, new BookingDraft(DAY, 1, dues.id(), 1, keeper.id(), null, null)));
        assertRefused(
                FinanceRefusal.COUNTERPARTY_NOT_HERE,
                () -> bookings.create(
                        keeperSession,
                        account,
                        new BookingDraft(DAY, 1, dues.id(), foreignEntry.id(), null, null, null)));
        assertRefused(
                FinanceRefusal.MEMBER_NOT_HERE,
                () -> bookings.create(
                        keeperSession, account, new BookingDraft(DAY, 1, dues.id(), null, foreigner.id(), null, null)));
        assertRefused(
                FinanceRefusal.BOOKING_PURPOSE_TOO_LONG,
                () -> bookings.create(
                        keeperSession,
                        account,
                        new BookingDraft(DAY, 1, dues.id(), null, null, null, "x".repeat(141))));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> bookings.setOpening(account, null, 100_000_000_000L, SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.BOOKING_DATE_OUT_OF_RANGE,
                () -> bookings.setOpening(account, LocalDate.of(1800, 1, 1), 0L, SYSTEM_ACTOR));

        var archived = categories.create(station.id(), new CategoryDraft(null, "Alt", CategoryDirection.BOTH));
        categories.setArchived(archived.id(), true);
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_ARCHIVED,
                () -> bookings.create(
                        keeperSession, account, new BookingDraft(DAY, 1, archived.id(), null, null, null, null)));

        var retired = categories.create(station.id(), new CategoryDraft(null, "Retired", CategoryDirection.BOTH));
        var kept = bookings.create(
                keeperSession, account, new BookingDraft(DAY, 7, retired.id(), null, null, null, "Kept"));
        categories.setArchived(retired.id(), true);
        var unchanged =
                bookings.update(keeperSession, kept, new BookingDraft(DAY, 7, retired.id(), null, null, null, "Kept"));
        assertEquals(retired.id(), unchanged.categoryId());
    }

    /** Viewers read and change nothing, other members and other stations do not find the booking, managers see no money. */
    @Test
    void onlyBookkeepersBook() {
        var cash = newAccount("Access");
        var bank = setup.createAccount(
                        station.id(), draft("Access bank"), only(keeper), RestrictionAudience.empty(), SYSTEM_ACTOR)
                .account();
        var booking = bookings.create(session(keeper), readable(keeper, cash), income(DAY, 100));
        var transfer = bookings.transfer(session(keeper), new TransferDraft(cash.id(), bank.id(), DAY, 50, null));
        var viewerSession = session(viewer);

        assertEquals(
                booking.id(), guards.requireBooking(viewerSession, booking.id()).id());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> bookings.create(viewerSession, readable(viewer, cash), income(DAY, 1)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> bookings.update(viewerSession, booking, income(DAY, 1)));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> bookings.delete(viewerSession, booking));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> bookings.updateTransfer(
                        viewerSession, transfer.getFirst(), new TransferDraft(0, 0, DAY, 1, null)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> bookings.setOpening(readable(viewer, cash), null, 0L, SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> bookings.transfer(viewerSession, new TransferDraft(cash.id(), bank.id(), DAY, 1, null)));
        assertRefused(FinanceRefusal.BOOKING_NOT_HERE, () -> guards.requireBooking(session(outsider), booking.id()));
        assertRefused(FinanceRefusal.BOOKING_NOT_HERE, () -> guards.requireBooking(session(foreigner), booking.id()));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> guards.requireAccount(stationSession(outsider, StationPermission.FINANCE_MANAGER), cash.id()));
        assertNull(bookings.bookings(viewerSession, readable(viewer, cash), 2026).stream()
                .filter(line -> line.booking().isTransfer())
                .findFirst()
                .orElseThrow()
                .otherAccountName());
        assertRefused(
                FinanceRefusal.BOOKING_NOT_A_TRANSFER,
                () -> bookings.updateTransfer(session(keeper), booking, new TransferDraft(0, 0, DAY, 1, null)));
    }

    /** A booking keeps the name of whoever it names; a category with bookings and the year start stay. */
    @Test
    void aBookingKeepsWhoItNames() {
        var account = readable(keeper, newAccount("Names"));
        var entry =
                addressBook.create(station.id(), new CounterpartyDraft("Lieferant GmbH", null, null, null, null, null));
        var used = categories.create(station.id(), new CategoryDraft(null, "Benutzt", CategoryDirection.EXPENSE));

        var toEntry = bookings.create(
                session(keeper), account, new BookingDraft(DAY, -100, used.id(), entry.id(), null, "ignored", null));
        var fromMember = bookings.create(
                session(keeper), account, new BookingDraft(DAY, 100, dues.id(), null, viewer.id(), null, null));

        assertEquals("Lieferant GmbH", toEntry.counterpartyName());
        assertEquals(viewer.id(), fromMember.memberId());
        assertFalse(fromMember.counterpartyName().isBlank());
        assertRefused(FinanceRefusal.CATEGORY_IN_USE, () -> categories.delete(used));
        assertRefused(FinanceRefusal.YEAR_START_LOCKED, () -> categories.saveSettings(station.id(), 7, null));
    }

    /** A transfer is a pair that counts as neither income nor spending, changed and removed together. */
    @Test
    void aTransferMovesMoneyBetweenAccounts() {
        var cash = newAccount("Transfer cash");
        var bank = newAccount("Transfer bank");
        var pair =
                bookings.transfer(session(keeper), new TransferDraft(cash.id(), bank.id(), DAY, 3_000, "Einzahlung"));

        assertEquals(-3_000, pair.getFirst().amountCents());
        assertEquals(3_000, pair.getLast().amountCents());
        assertNull(pair.getFirst().categoryId());
        var summary = bookings.summary(readable(keeper, bank), 2026);
        assertEquals(0, summary.incomeCents());
        assertEquals(3_000, summary.transferCents());
        var line =
                bookings.bookings(session(keeper), readable(keeper, bank), 2026).getFirst();
        assertEquals(cash.id(), line.otherAccountId());
        assertEquals("Transfer cash", line.otherAccountName());

        var moved = bookings.updateTransfer(
                session(keeper), pair.getLast(), new TransferDraft(0, 0, DAY.plusDays(2), 4_000, "Mehr"));
        assertEquals(-4_000, moved.getFirst().amountCents());
        assertRefused(
                FinanceRefusal.BOOKING_IS_TRANSFER,
                () -> bookings.update(session(keeper), pair.getFirst(), income(DAY, 1)));
        assertRefused(
                FinanceRefusal.TRANSFER_SAME_ACCOUNT,
                () -> bookings.transfer(session(keeper), new TransferDraft(cash.id(), cash.id(), DAY, 1, null)));
        assertRefused(
                FinanceRefusal.TRANSFER_AMOUNT_NOT_POSITIVE,
                () -> bookings.transfer(session(keeper), new TransferDraft(cash.id(), bank.id(), DAY, 0, null)));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> bookings.transfer(
                        session(keeper), new TransferDraft(cash.id(), bank.id(), DAY, 100_000_000_000L, null)));

        bookings.delete(session(keeper), pair.getFirst());
        assertTrue(bookingRepo.findById(pair.getLast().id()).isEmpty());
    }

    /** Somebody who keeps the books of only one side of a transfer does not remove it. */
    @Test
    void aTransferNeedsBothBookkeepers() {
        var mine = newAccount("Mine");
        var theirs = setup.createAccount(
                        station.id(), draft("Theirs"), only(outsider), RestrictionAudience.empty(), SYSTEM_ACTOR)
                .account();
        var shared = setup.createAccount(
                        station.id(),
                        draft("Shared side"),
                        only(keeper, outsider),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var pair = bookings.transfer(session(outsider), new TransferDraft(theirs.id(), shared.id(), DAY, 10, null));

        assertRefused(FinanceRefusal.ACCOUNT_NOT_HERE, () -> bookings.delete(session(keeper), pair.getLast()));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> bookings.transfer(session(keeper), new TransferDraft(mine.id(), theirs.id(), DAY, 1, null)));
    }

    /** An archived account takes no bookings, changes or transfers; an account with records is archived, not removed. */
    @Test
    void anArchivedAccountTakesNothing() {
        var cash = newAccount("Archived");
        var bank = newAccount("Archived bank");
        var booking = bookings.create(session(keeper), readable(keeper, cash), income(DAY, 10));
        setup.setArchived(cash.id(), true, SYSTEM_ACTOR);

        assertRefused(
                FinanceRefusal.ACCOUNT_ARCHIVED,
                () -> bookings.create(session(keeper), readable(keeper, cash), income(DAY, 1)));
        assertRefused(FinanceRefusal.ACCOUNT_ARCHIVED, () -> bookings.update(session(keeper), booking, income(DAY, 1)));
        assertRefused(
                FinanceRefusal.ACCOUNT_ARCHIVED,
                () -> bookings.transfer(session(keeper), new TransferDraft(bank.id(), cash.id(), DAY, 1, null)));
        assertRefused(FinanceRefusal.ACCOUNT_HAS_RECORDS, () -> setup.deleteAccount(cash.id(), SYSTEM_ACTOR));
        setup.deleteAccount(bank.id(), SYSTEM_ACTOR);
        assertTrue(financeAccounts.findById(bank.id()).isEmpty());
    }

    /** A closed year takes no bookings, changes or removals; the books cannot start after a booking. */
    @Test
    void aClosedYearIsLocked() {
        var closedAccount = newAccount("Closed");
        var other = newAccount("Closed other");
        var account = readable(keeper, closedAccount);
        var booking = bookings.create(session(keeper), account, income(LocalDate.of(2025, 5, 1), 100));
        var transfer = bookings.transfer(
                session(keeper), new TransferDraft(other.id(), closedAccount.id(), LocalDate.of(2025, 6, 1), 5, null));
        assertRefused(
                FinanceRefusal.OPENING_AFTER_BOOKINGS,
                () -> bookings.setOpening(account, LocalDate.of(2025, 6, 1), 0L, SYSTEM_ACTOR));

        bookingRepo.close(closedAccount.id(), 2025, keeper.id());

        assertTrue(bookings.summary(account, 2025).closed());
        assertRefused(
                FinanceRefusal.YEAR_CLOSED,
                () -> bookings.create(session(keeper), account, income(LocalDate.of(2025, 7, 1), 100)));
        assertRefused(
                FinanceRefusal.YEAR_CLOSED,
                () -> bookings.update(session(keeper), booking, income(LocalDate.of(2026, 7, 1), 100)));
        assertRefused(FinanceRefusal.YEAR_CLOSED, () -> bookings.delete(session(keeper), booking));
        assertRefused(
                FinanceRefusal.YEAR_CLOSED,
                () -> bookings.updateTransfer(
                        session(keeper),
                        transfer.getFirst(),
                        new TransferDraft(0, 0, LocalDate.of(2026, 1, 5), 5, null)));
        assertRefused(
                FinanceRefusal.OPENING_AFTER_BOOKINGS, () -> bookings.setOpening(account, null, 0L, SYSTEM_ACTOR));
        assertRefused(FinanceRefusal.ACCOUNT_HAS_RECORDS, () -> setup.deleteAccount(closedAccount.id(), SYSTEM_ACTOR));

        var opened = readable(keeper, newAccount("Opened"));
        bookings.setOpening(opened, LocalDate.of(2026, 1, 1), 0L, SYSTEM_ACTOR);
        assertRefused(
                FinanceRefusal.BOOKING_BEFORE_OPENING,
                () -> bookings.create(session(keeper), opened, income(LocalDate.of(2025, 12, 31), 1)));
    }

    /** A booking changed into another year gets a number there. */
    @Test
    void aChangedBookingMovesYears() {
        var account = readable(keeper, newAccount("Moving"));
        var booking = bookings.create(session(keeper), account, income(DAY, 700));

        var moved = bookings.update(session(keeper), booking, income(LocalDate.of(2027, 2, 1), 800));

        assertEquals(2027, moved.year());
        assertEquals(800, moved.amountCents());
        assertRefused(FinanceRefusal.BOOKING_NOT_HERE, () -> guards.requireBooking(session(keeper), Integer.MAX_VALUE));
        assertTrue(bookings.currentYear(session(keeper)) >= 2026);
    }

    /**
     * Each booking offers what the reader may do with it, and what it leaves out is refused: the keeper changes and
     * removes it, a viewer does nothing, an archived account still removes but no longer changes, and a closed year
     * takes nothing.
     */
    @Test
    void eachBookingOffersWhatTheReaderMayDo() {
        var cash = newAccount("Kasse Aktionen");
        var booked = bookings.create(session(keeper), readable(keeper, cash), income(DAY, 1_000));

        assertEquals(List.of(BookingAction.EDIT, BookingAction.DELETE), actionsOf(keeper, cash, booked));
        assertEquals(List.of(), actionsOf(viewer, cash, booked));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> bookings.delete(session(viewer), booked));

        setup.setArchived(cash.id(), true, SYSTEM_ACTOR);
        assertEquals(List.of(BookingAction.DELETE), actionsOf(keeper, cash, booked));
        assertRefused(
                FinanceRefusal.ACCOUNT_ARCHIVED, () -> bookings.update(session(keeper), booked, income(DAY, 2_000)));
        setup.setArchived(cash.id(), false, SYSTEM_ACTOR);

        bookingRepo.close(cash.id(), booked.year(), null);
        assertEquals(List.of(), actionsOf(keeper, cash, booked));
        assertRefused(FinanceRefusal.YEAR_CLOSED, () -> bookings.delete(session(keeper), booked));
    }

    /**
     * A transfer offers what both its sides allow: an archived account on the other side leaves only removing it, and
     * a closed year there leaves nothing.
     */
    @Test
    void aTransferOffersWhatBothSidesAllow() {
        var from = newAccount("Giro Umbuchung Aktionen");
        var to = newAccount("Kasse Umbuchung Aktionen");
        var out = bookings.transfer(session(keeper), new TransferDraft(from.id(), to.id(), DAY, 500, "Wechselgeld"))
                .getFirst();
        assertEquals(List.of(BookingAction.EDIT, BookingAction.DELETE), actionsOf(keeper, from, out));

        setup.setArchived(to.id(), true, SYSTEM_ACTOR);
        assertEquals(List.of(BookingAction.DELETE), actionsOf(keeper, from, out));
        setup.setArchived(to.id(), false, SYSTEM_ACTOR);

        bookingRepo.close(to.id(), out.year(), null);
        assertEquals(List.of(), actionsOf(keeper, from, out));
        assertRefused(FinanceRefusal.YEAR_CLOSED, () -> bookings.delete(session(keeper), out));
    }

    private static List<BookingAction> actionsOf(StationMember member, FinanceAccount account, FinanceBooking booking) {
        return bookings.bookings(session(member), readable(member, account), booking.year()).stream()
                .filter(line -> line.booking().id() == booking.id())
                .findFirst()
                .orElseThrow()
                .actions();
    }

    private static FinanceAccount newAccount(String name) {
        return setup.createAccount(station.id(), draft(name), only(keeper), only(viewer), SYSTEM_ACTOR)
                .account();
    }

    private static BookingDraft income(LocalDate day, long cents) {
        return new BookingDraft(day, cents, dues.id(), null, null, null, null);
    }

    private static ReadableAccount readable(StationMember member, FinanceAccount account) {
        return guards.requireAccount(session(member), account.id());
    }

    private static StationSession session(StationMember member) {
        return stationSession(member);
    }

    private static AccountDraft draft(String name) {
        return new AccountDraft(holder.id(), name, AccountKind.CASH, null, null, null, false);
    }

    private static RestrictionAudience only(StationMember... members) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                Arrays.stream(members).map(StationMember::id).toList(),
                RestrictionMode.AND);
    }
}
