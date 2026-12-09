/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountOpening;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BookingAction;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.ReadableFund;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * What is booked on a station's accounts: income and spending with a category, and transfers between two
 * accounts, which are a pair of bookings counting as neither.
 *
 * <p>Bookings are read by whoever reads the account and made, changed and removed by its bookkeepers; a
 * transfer needs the bookkeepers of both accounts. Every booking is numbered within its account and financial
 * year. A booking never lies before the day the account's books start, and never in a financial year that is
 * closed: a mistake found after the close is corrected with a booking in an open year. The booking that
 * paid an invoice is changed and removed through the invoice only.
 */
@Singleton
public class FinanceBookingService {
    private static final Logger log = LoggerFactory.getLogger(FinanceBookingService.class);
    private static final int PURPOSE_LIMIT = 140;
    private static final int FIRST_YEAR = 1900;
    private static final int LAST_YEAR = 2200;

    private final FinanceBookingRepository bookings;
    private final FinanceAccountRepository accounts;
    private final FinanceCategoryRepository categories;
    private final FinanceInvoiceRepository invoices;
    private final FinanceDuesRepository dues;
    private final FinanceAccessService access;
    private final PayeeNames payees;
    private final StationRepository stations;
    private final FinanceFundRepository funds;
    private final FinanceChangeLog changes;
    private final FundShares shares;
    private final FinanceHolderRepository holders;

    @Inject
    public FinanceBookingService(
            FinanceBookingRepository bookings,
            FinanceAccountRepository accounts,
            FinanceCategoryRepository categories,
            FinanceInvoiceRepository invoices,
            FinanceDuesRepository dues,
            FinanceAccessService access,
            PayeeNames payees,
            FinanceFundRepository funds,
            StationRepository stations,
            FinanceChangeLog changes,
            FinanceHolderRepository holders) {
        this.funds = funds;
        this.bookings = bookings;
        this.accounts = accounts;
        this.categories = categories;
        this.invoices = invoices;
        this.dues = dues;
        this.access = access;
        this.payees = payees;
        this.stations = stations;
        this.changes = changes;
        this.holders = holders;
        this.shares = new FundShares(funds, accounts, holders, changes);
    }

    /**
     * Builds the service for a caller with no payments of partner stations to look at, as most tests are.
     *
     * @param bookings   the bookings
     * @param accounts   the accounts
     * @param categories the categories
     * @param invoices   the invoices
     * @param dues       the dues
     * @param access     who reaches which account
     * @param payees     the names of payees
     * @param funds      the funds
     * @param stations   the stations
     */
    public FinanceBookingService(
            FinanceBookingRepository bookings,
            FinanceAccountRepository accounts,
            FinanceCategoryRepository categories,
            FinanceInvoiceRepository invoices,
            FinanceDuesRepository dues,
            FinanceAccessService access,
            PayeeNames payees,
            FinanceFundRepository funds,
            StationRepository stations) {
        this(
                bookings,
                accounts,
                categories,
                invoices,
                dues,
                access,
                payees,
                funds,
                stations,
                new FinanceChangeLog(new FinanceChangeRepository(), categories, funds),
                new FinanceHolderRepository());
    }

    /**
     * The bookings of an account the caller reads, in one financial year.
     *
     * <p>The other side of a transfer is named only when the caller reads that account too.
     *
     * @param session the caller
     * @param account the account, already checked by {@link FinanceBookingGuards}
     * @param year    the financial year
     * @return the bookings, the earliest first
     */
    public List<BookingLine> bookings(StationSession session, ReadableAccount account, int year) {
        return withActions(access.actorOf(session), account, year, bookingsFor(readableIds(session), account, year));
    }

    /**
     * The bookings of a list with what the actor may do with each, each action allowed exactly where its request
     * passes the checks of this service, {@link FinanceFundService#moveBookings} and the donation receipt of
     * {@link FinanceDocumentService}. What the rows share is read once for the list, so the actions cost no query per
     * row.
     *
     * <p>A booking that paid an invoice or a claim changes with it only, and one a receipt confirms stays as it is. A
     * booking is changed and removed by whoever keeps the books of its fund, a transfer by whoever keeps those of both
     * sides, and none in a closed year; an archived account still lets a booking go. Moving to another fund and
     * issuing a donation receipt are for whoever keeps the books of the whole account; the people of a partner
     * station do neither, nor touch a transfer.
     *
     * @param actor   who reads the list
     * @param account the account, as the actor reads it
     * @param year    the financial year of the list
     * @param lines   the bookings
     * @return the bookings with their actions
     */
    public List<BookingLine> withActions(
            FinanceActor actor, ReadableAccount account, int year, List<BookingLine> lines) {
        if (lines.isEmpty()) return lines;
        var context = new ActionContext(actor, account.account(), year);
        return lines.stream()
                .map(line -> line.withActions(context.actionsOf(line)))
                .toList();
    }

    /**
     * What the rows of one account's list in one year share for their actions, read once: the closed years of both
     * sides of a transfer, the account's funds with their holders, the categories of donations and the station's day.
     *
     * <p>Two rules are deliberate second copies of checks elsewhere, since the list may not query per row: the holder of
     * a booking's fund, as {@link FinanceAccessService#holderOf} finds it, and a holder issuing receipts, as
     * {@link FinanceDocumentService} refuses one that does not.
     */
    private final class ActionContext {
        private final FinanceActor actor;
        private final FinanceAccount account;
        private final int year;
        private final Map<Integer, Boolean> lockedAccounts = new HashMap<>();
        private final boolean wholeKeeper;
        private final Set<Integer> openFunds;
        private final Map<Integer, Integer> holderOfFund;
        private final Set<Integer> donationCategories;
        private final Map<Integer, Boolean> issuesReceipts = new HashMap<>();
        private final LocalDate today;

        ActionContext(FinanceActor actor, FinanceAccount account, int year) {
            this.actor = actor;
            this.account = account;
            this.year = year;
            this.wholeKeeper = !actor.partner()
                    && actor.account(account.id())
                            .map(whole -> whole.access().books())
                            .orElse(false);
            var parts = funds.findByAccount(account.id());
            this.openFunds = parts.stream()
                    .filter(fund -> !fund.archived())
                    .map(FinanceFund::id)
                    .collect(Collectors.toSet());
            this.holderOfFund = parts.stream().collect(Collectors.toMap(FinanceFund::id, FinanceFund::holderId));
            this.donationCategories = wholeKeeper
                    ? categories.findByStation(account.stationId()).stream()
                            .filter(FinanceCategory::donation)
                            .map(FinanceCategory::id)
                            .collect(Collectors.toSet())
                    : Set.of();
            this.today =
                    StationFormat.today(stations.findById(account.stationId()).orElse(null));
        }

        List<BookingAction> actionsOf(BookingLine line) {
            var booking = line.booking();
            var allowed = EnumSet.noneOf(BookingAction.class);
            boolean confirmed = line.confirmedBy() != null;
            boolean paying = line.invoiceId() != null || line.claimId() != null;
            boolean locked = locked(account.id());
            Integer other = booking.isTransfer() ? line.otherAccountId() : null;
            if (!paying && !confirmed && !locked && keepsBothSides(line) && (other == null || !locked(other))) {
                if (!account.archived() && (other == null || !archived(other))) allowed.add(BookingAction.EDIT);
                allowed.add(BookingAction.DELETE);
            }
            boolean withinAccount = other != null && other == account.id();
            boolean elsewhere = openFunds.stream().anyMatch(fund -> !fund.equals(booking.fundId()));
            if (wholeKeeper && elsewhere && !paying && !confirmed && !locked && !withinAccount) {
                allowed.add(BookingAction.MOVE);
            }
            if (!confirmed && mayConfirm(booking)) allowed.add(BookingAction.ISSUE_RECEIPT);
            return List.copyOf(allowed);
        }

        private boolean locked(int accountId) {
            return lockedAccounts.computeIfAbsent(accountId, id -> bookings.isLocked(id, year));
        }

        /** Whether the other account of a transfer is archived, as the actor reaches it whole or through a fund. */
        private boolean archived(int accountId) {
            return actor.account(accountId)
                    .map(ReadableAccount::account)
                    .or(() -> actor.funds().stream()
                            .filter(fund -> fund.account().id() == accountId)
                            .map(ReadableFund::account)
                            .findFirst())
                    .map(FinanceAccount::archived)
                    .orElse(true);
        }

        private boolean keepsBothSides(BookingLine line) {
            var booking = line.booking();
            if (!actor.mayKeep(account.id(), booking.fundId())) return false;
            if (!booking.isTransfer()) return true;
            Integer other = line.otherAccountId();
            return !actor.partner() && other != null && actor.mayKeep(other, line.otherFundId());
        }

        private boolean mayConfirm(FinanceBooking booking) {
            Integer categoryId = booking.categoryId();
            if (booking.amountCents() <= 0 || categoryId == null || !donationCategories.contains(categoryId)) {
                return false;
            }
            if (booking.bookedOn().isAfter(today)) return false;
            Integer fundId = booking.fundId();
            int holderId = fundId == null ? account.holderId() : holderOfFund.getOrDefault(fundId, account.holderId());
            return issuesReceipts.computeIfAbsent(holderId, id -> holders.findById(id)
                    .map(holder -> holder.mayIssueDonationReceipts() && holder.exemptionCurrentOn(today))
                    .orElse(false));
        }
    }

    /**
     * The accounts a member reads.
     *
     * @param session the member
     * @return the ids of the accounts
     */
    public Set<Integer> readableIds(StationSession session) {
        var readable = new HashSet<Integer>();
        access.readable(session).forEach(other -> readable.add(other.account().id()));
        return readable;
    }

    /**
     * The bookings of an account in one financial year, for a reader who reads a set of accounts.
     *
     * <p>The other side of a transfer is named only when the reader reads that account too.
     *
     * @param readable the accounts the reader reads
     * @param account  the account, already known to be read by the reader
     * @param year     the financial year
     * @return the bookings, the earliest first
     */
    public List<BookingLine> bookingsFor(Set<Integer> readable, ReadableAccount account, int year) {
        requireYearInRange(year);
        return bookings.findByAccountAndYear(account.account().id(), year, account.fundId()).stream()
                .map(line -> {
                    Integer other = line.otherAccountId();
                    return other == null || readable.contains(other)
                            ? line
                            : new BookingLine(
                                    line.booking(),
                                    line.reference(),
                                    null,
                                    null,
                                    null,
                                    line.invoiceId(),
                                    line.confirmedBy(),
                                    line.claimId(),
                                    line.duesPlanId(),
                                    line.statementId(),
                                    line.statementLineId(),
                                    line.statementAt(),
                                    line.actions());
                })
                .toList();
    }

    /**
     * What an account the caller reads held and moved in one financial year. A year that ends before the
     * account's books start held nothing; the balance counts the bookings up to today at the station.
     *
     * @param readable the account, already checked by {@link FinanceBookingGuards}
     * @param year     the financial year
     * @return the summary
     */
    public AccountSummary summary(ReadableAccount readable, int year) {
        var account = readable.account();
        int accountId = account.id();
        Integer fundId = readable.fundId();
        requireYearInRange(year);
        var span = settingsOf(account.stationId()).yearNamed(year);
        var start = openingOf(account, fundId);
        LocalDate openingOn = start.openingOn();
        boolean beforeBooks = openingOn != null && !span.end().isAfter(openingOn);
        long held = beforeBooks ? 0 : start.balanceCents();
        long opening = held + bookings.sumBefore(accountId, fundId, span.start());
        var moved = bookings.movements(accountId, fundId, span.start(), span.end());
        long closing = opening + moved[0] - moved[1] + moved[2];
        long balance = start.balanceCents()
                + bookings.sumBefore(
                        accountId, fundId, today(account.stationId()).plusDays(1));
        return new AccountSummary(
                year,
                span.start(),
                span.end(),
                opening,
                moved[0],
                moved[1],
                moved[2],
                closing,
                balance,
                bookings.isLocked(accountId, year),
                start.openingOn(),
                start.balanceCents());
    }

    /**
     * Where the books of an account, or of one fund of it, start: the account's day, and the account's balance or
     * the fund's share of it.
     */
    private AccountOpening openingOf(FinanceAccount account, @Nullable Integer fundId) {
        var start = accounts.openingOf(account.id());
        if (fundId == null) return start;
        long share =
                funds.findById(fundId).map(FinanceFund::openingBalanceCents).orElse(0L);
        return new AccountOpening(start.openingOn(), share);
    }

    /**
     * The fund an account is narrowed to.
     *
     * @param readable the account as the caller reads it
     * @return the fund, empty for the whole account
     */
    public Optional<FinanceFund> fundOf(ReadableAccount readable) {
        Integer fundId = readable.fundId();
        return fundId == null ? Optional.empty() : funds.findById(fundId);
    }

    /**
     * Sets the day an account's books start and what it held then. The balance is the sum of the funds' shares: the
     * first fund takes what the other funds do not hold, as when a fund's share is set, and a balance below what the
     * other funds hold is refused.
     *
     * @param readable     the account, already checked by {@link FinanceBookingGuards}; the caller keeps its books
     * @param openingOn    the day, or null for none
     * @param balanceCents what the account held on that day, or null to keep it and set the day only
     * @param actor        who sets it
     * @return where the books start now
     */
    public AccountOpening setOpening(
            ReadableAccount readable, @Nullable LocalDate openingOn, @Nullable Long balanceCents, ChangeActor actor) {
        var account = keptWhole(readable);
        int accountId = account.id();
        if (balanceCents != null) FinanceAmounts.requireWithinLimit(balanceCents);
        if (openingOn != null) requireDayInRange(openingOn);
        return Transactions.call(() -> {
            bookings.lockAccount(accountId);
            if (bookings.anyClosed(accountId)) throw FinanceRefusal.OPENING_AFTER_BOOKINGS.raise();
            if (openingOn != null && bookings.bookedBefore(accountId, openingOn)) {
                throw FinanceRefusal.OPENING_AFTER_BOOKINGS.raise();
            }
            if (balanceCents != null) shares.openWith(account.stationId(), accountId, balanceCents, actor);
            long balance = shares.total(accountId);
            var before = accounts.openingOf(accountId);
            accounts.setOpening(accountId, openingOn, balance);
            var after = accounts.openingOf(accountId);
            changes.record(
                    actor,
                    ChangeEntry.of(
                                    account.stationId(),
                                    ChangeSubject.ACCOUNT,
                                    accountId,
                                    ChangeAction.CHANGED,
                                    account.name())
                            .on(accountId, null)
                            .fields(openingFields(before), openingFields(after)));
            return after;
        });
    }

    /**
     * Books money on an account.
     *
     * @param session  the caller
     * @param readable the account, already checked by {@link FinanceBookingGuards}; the caller keeps its books
     * @param draft    the booking entered
     * @return the stored booking
     */
    public FinanceBooking create(StationSession session, ReadableAccount readable, BookingDraft draft) {
        return create(readable, draft, ChangeActor.of(session));
    }

    /**
     * Books a payment of dues on the category and fund of its plan, which the plan keeps in use even after they
     * were archived, so dues opened again later can still be paid.
     *
     * @param readable the plan's account
     * @param draft    the payment on the plan's category
     * @param actor    who books
     * @return the stored booking
     */
    FinanceBooking createForPlan(ReadableAccount readable, BookingDraft draft, ChangeActor actor) {
        return create(readable, draft, actor, false);
    }

    /**
     * Books the payment of an invoice on the fund it belongs to, which may have been archived since the invoice was
     * kept for it.
     *
     * @param readable  the invoice's account; the caller keeps its books
     * @param draft     the payment
     * @param actor     who books
     * @return the stored booking
     */
    FinanceBooking createForInvoice(ReadableAccount readable, BookingDraft draft, ChangeActor actor) {
        return create(readable, draft, actor, true, false);
    }

    /**
     * Books money on an account, for whoever keeps its books, a member of the station or the people of a partner
     * station the account is shared with as manager.
     *
     * @param readable  the account, already checked; the caller keeps its books
     * @param draft     the booking entered
     * @param actor     who books
     * @return the stored booking
     */
    public FinanceBooking create(ReadableAccount readable, BookingDraft draft, ChangeActor actor) {
        return create(readable, draft, actor, true);
    }

    private FinanceBooking create(
            ReadableAccount readable, BookingDraft draft, ChangeActor actor, boolean refuseArchivedCategory) {
        return create(readable, draft, actor, refuseArchivedCategory, refuseArchivedCategory);
    }

    private FinanceBooking create(
            ReadableAccount readable,
            BookingDraft draft,
            ChangeActor actor,
            boolean refuseArchivedCategory,
            boolean refuseArchivedFund) {
        var account = keptBooks(readable);
        int accountId = account.id();
        if (account.archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        var checked = checked(readable, draft, refuseArchivedCategory, refuseArchivedFund);
        return Transactions.call(() -> {
            bookings.lockAccount(accountId);
            requireAfterOpening(account, checked.bookedOn());
            int year = openYearOf(account, checked.bookedOn());
            var created =
                    bookings.create(withNumber(checked, year, bookings.nextNumber(accountId, year), actor.memberId()));
            changes.booking(actor, ChangeAction.CREATED, null, created);
            log.info("Booked {} on finance account {}", created.id(), accountId);
            return created;
        });
    }

    /**
     * Changes a booking that is not part of a transfer.
     *
     * @param session  the caller, who keeps the books of the booking's account
     * @param existing the booking, already checked by {@link FinanceBookingGuards}
     * @param draft    the booking entered
     * @return the stored booking
     */
    public FinanceBooking update(StationSession session, FinanceBooking existing, BookingDraft draft) {
        if (existing.isTransfer()) throw FinanceRefusal.BOOKING_IS_TRANSFER.raise();
        requireNoPayment(existing);
        var readable = access.requireBookkeeperOfFund(session, existing.accountId(), existing.fundId());
        return updateOn(readable, existing, draft, ChangeActor.of(session));
    }

    /**
     * Changes a booking that is not part of a transfer, on an account whose books the caller keeps.
     *
     * @param account  the account, whose books the caller keeps
     * @param existing the booking, on that account
     * @param draft    the booking entered
     * @param actor    who changes it
     * @return the stored booking
     */
    public FinanceBooking updateOn(
            FinanceAccount account, FinanceBooking existing, BookingDraft draft, ChangeActor actor) {
        return updateOn(new ReadableAccount(account, AccountAccess.BOOKKEEPER), existing, draft, actor);
    }

    /**
     * Changes a booking that is not part of a transfer, for whoever keeps the books of its account or of the fund the
     * account is narrowed to.
     *
     * @param readable the account as the caller keeps its books
     * @param existing the booking, on that account
     * @param draft    the booking entered
     * @param actor    who changes it
     * @return the stored booking
     */
    public FinanceBooking updateOn(
            ReadableAccount readable, FinanceBooking existing, BookingDraft draft, ChangeActor actor) {
        var account = readable.account();
        if (existing.accountId() != account.id()) throw FinanceRefusal.BOOKING_NOT_HERE.raise();
        if (existing.isTransfer()) throw FinanceRefusal.BOOKING_IS_TRANSFER.raise();
        requireNoPayment(existing);
        if (account.archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        var kept = draft.fundId() == null ? withFund(draft, existing.fundId()) : draft;
        var checked = checked(
                readable,
                kept,
                !Objects.equals(draft.categoryId(), existing.categoryId()),
                !Objects.equals(kept.fundId(), existing.fundId()));
        return Transactions.call(() -> {
            bookings.lockAccount(account.id());
            var current = bookings.findById(existing.id()).orElseThrow(FinanceRefusal.BOOKING_NOT_HERE::raise);
            if (bookings.isLocked(account.id(), current.year())) throw FinanceRefusal.YEAR_CLOSED.raise();
            requireUnconfirmed(current);
            requireUnmatched(current, checked.bookedOn(), checked.amountCents());
            requireAfterOpening(account, checked.bookedOn());
            int year = openYearOf(account, checked.bookedOn());
            int number = year == current.year() ? current.number() : bookings.nextNumber(account.id(), year);
            var changed = withNumber(checked, year, number, null);
            var stored = bookings.update(withId(changed, current)).orElseThrow(FinanceRefusal.BOOKING_NOT_HERE::raise);
            changes.booking(actor, ChangeAction.CHANGED, current, stored);
            return stored;
        });
    }

    /**
     * Removes a booking, or both bookings of a transfer.
     *
     * @param session  the caller, who keeps the books of every account the booking touches
     * @param existing the booking, already checked by {@link FinanceBookingGuards}
     */
    public void delete(StationSession session, FinanceBooking existing) {
        requireNoPayment(existing);
        var affected = affectedBy(existing);
        affected.forEach(booking -> access.requireBookkeeperOfFund(session, booking.accountId(), booking.fundId()));
        Transactions.run(() -> {
            affected.stream().map(FinanceBooking::accountId).distinct().sorted().forEach(bookings::lockAccount);
            for (var booking : affected) {
                if (bookings.isLocked(booking.accountId(), booking.year())) throw FinanceRefusal.YEAR_CLOSED.raise();
                requireUnconfirmed(booking);
            }
            var actor = ChangeActor.of(session);
            affected.forEach(booking -> remove(actor, booking));
        });
        log.info("Removed finance booking {} and what belonged to it", existing.id());
    }

    /**
     * Takes the lock on an account's bookings for the running transaction. Whoever also locks rows that depend on
     * the bookings, such as dues, takes this lock first, so two writers never wait on each other the other way round.
     *
     * @param accountId the account
     */
    void lockAccount(int accountId) {
        bookings.lockAccount(accountId);
    }

    /**
     * Removes a booking of its own, not part of a transfer and paying no invoice or dues, from an account whose
     * books the caller keeps. A transfer touches a second account and is removed by those who keep the books of both.
     *
     * @param account  the account, whose books the caller keeps
     * @param existing the booking, on that account
     * @param actor    who removes it
     */
    public void deleteSingle(FinanceAccount account, FinanceBooking existing, ChangeActor actor) {
        if (existing.accountId() != account.id()) throw FinanceRefusal.BOOKING_NOT_HERE.raise();
        if (existing.isTransfer()) throw FinanceRefusal.BOOKING_IS_TRANSFER.raise();
        requireNoPayment(existing);
        Transactions.run(() -> {
            bookings.lockAccount(account.id());
            if (bookings.isLocked(account.id(), existing.year())) throw FinanceRefusal.YEAR_CLOSED.raise();
            requireUnconfirmed(existing);
            remove(actor, existing);
        });
        log.info("Removed finance booking {}", existing.id());
    }

    /**
     * Removes the booking that paid an invoice or dues, as the payment is undone. Like every removal it is
     * refused in a closed year and for a donation a receipt confirms. The caller checks who may undo the payment.
     *
     * @param bookingId the booking
     * @param actor     who undoes the payment
     */
    void removePayment(int bookingId, ChangeActor actor) {
        var booking = bookings.findById(bookingId).orElse(null);
        if (booking == null) return;
        Transactions.run(() -> {
            bookings.lockAccount(booking.accountId());
            if (bookings.isLocked(booking.accountId(), booking.year())) throw FinanceRefusal.YEAR_CLOSED.raise();
            requireUnconfirmed(booking);
            remove(actor, booking);
        });
    }

    /**
     * Removes a booking and keeps a full copy of it in the change log, so its number stays explained. Every removal
     * of a booking passes through here.
     */
    private void remove(ChangeActor actor, FinanceBooking booking) {
        changes.booking(actor, ChangeAction.DELETED, booking, null);
        bookings.delete(booking.id(), booking.stationId());
    }

    /**
     * Moves money from one account of the caller's station to another.
     *
     * @param session the caller, who keeps the books of both accounts
     * @param draft   the transfer entered
     * @return both bookings, the one taking the money out first
     */
    public List<FinanceBooking> transfer(StationSession session, TransferDraft draft) {
        var fromSide = access.requireBookkeeperOfFund(session, draft.fromAccountId(), draft.fromFundId());
        var toSide = access.requireBookkeeperOfFund(session, draft.toAccountId(), draft.toFundId());
        var from = fromSide.account();
        var to = toSide.account();
        Integer fromFund = fundFor(fromSide, draft.fromFundId(), true);
        Integer toFund = fundFor(toSide, draft.toFundId(), true);
        var day = checkedTransfer(from, fromFund, to, toFund, draft);
        String purpose = checkedPurpose(draft.purpose());
        var transferId = UUID.randomUUID();
        return Transactions.call(() -> {
            lockBoth(from, to);
            requireAfterOpening(from, day);
            requireAfterOpening(to, day);
            var actor = ChangeActor.of(session);
            var out = book(from, fromFund, day, -draft.amountCents(), purpose, transferId, actor);
            var in = book(to, toFund, day, draft.amountCents(), purpose, transferId, actor);
            changes.booking(actor, ChangeAction.CREATED, null, out);
            changes.booking(actor, ChangeAction.CREATED, null, in);
            return List.of(out, in);
        });
    }

    /**
     * Changes a transfer: its day, amount and purpose. Its two accounts stay.
     *
     * @param session  the caller, who keeps the books of both accounts
     * @param existing either booking of the transfer, already checked by {@link FinanceBookingGuards}
     * @param draft    the transfer entered; its accounts are ignored
     * @return both bookings, the one taking the money out first
     */
    public List<FinanceBooking> updateTransfer(StationSession session, FinanceBooking existing, TransferDraft draft) {
        UUID transferId = existing.transferId();
        if (transferId == null) throw FinanceRefusal.BOOKING_NOT_A_TRANSFER.raise();
        var pair = bookings.findTransfer(existing.stationId(), transferId);
        var out = pair.getFirst();
        var in = pair.getLast();
        var from = access.requireBookkeeperOfFund(session, out.accountId(), out.fundId())
                .account();
        var to = access.requireBookkeeperOfFund(session, in.accountId(), in.fundId())
                .account();
        var day = checkedTransfer(
                from,
                out.fundId(),
                to,
                in.fundId(),
                new TransferDraft(from.id(), to.id(), draft.bookedOn(), draft.amountCents(), draft.purpose()));
        String purpose = checkedPurpose(draft.purpose());
        return Transactions.call(() -> {
            lockBoth(from, to);
            requireAfterOpening(from, day);
            requireAfterOpening(to, day);
            var locked = bookings.findTransfer(existing.stationId(), transferId);
            if (locked.size() != 2) throw FinanceRefusal.BOOKING_NOT_HERE.raise();
            var currentOut = locked.getFirst();
            var currentIn = locked.getLast();
            if (bookings.isLocked(from.id(), currentOut.year()) || bookings.isLocked(to.id(), currentIn.year())) {
                throw FinanceRefusal.YEAR_CLOSED.raise();
            }
            requireUnmatched(currentOut, day, -draft.amountCents());
            requireUnmatched(currentIn, day, draft.amountCents());
            var changedOut = moved(currentOut, from, day, -draft.amountCents(), purpose);
            var changedIn = moved(currentIn, to, day, draft.amountCents(), purpose);
            var storedOut = bookings.update(changedOut).orElseThrow(FinanceRefusal.BOOKING_NOT_HERE::raise);
            var storedIn = bookings.update(changedIn).orElseThrow(FinanceRefusal.BOOKING_NOT_HERE::raise);
            var actor = ChangeActor.of(session);
            changes.booking(actor, ChangeAction.CHANGED, currentOut, storedOut);
            changes.booking(actor, ChangeAction.CHANGED, currentIn, storedIn);
            return List.of(storedOut, storedIn);
        });
    }

    /**
     * Refuses a booking that paid an invoice, dues or a partner station's dues copied here, which change and go with
     * those only, and a donation a receipt confirms, which stays as confirmed.
     *
     * @param booking the booking
     */
    private void requireNoPayment(FinanceBooking booking) {
        if (invoices.paidBy(booking.id()).isPresent()) throw FinanceRefusal.BOOKING_PAYS_INVOICE.raise();
        if (dues.entryPaidBy(booking.id()).isPresent()) throw FinanceRefusal.BOOKING_PAYS_DUES.raise();
        if (bookings.paysClaim(booking.id())) throw FinanceRefusal.BOOKING_PAYS_EXPECTED.raise();
        requireUnconfirmed(booking);
    }

    /**
     * Refuses a new amount or day for a booking a bank statement line is matched to, since the line sets both. The
     * rest of the booking stays open to change. Checked under the account's lock, which confirming a line takes too.
     */
    private void requireUnmatched(FinanceBooking booking, LocalDate day, long amountCents) {
        boolean moved =
                booking.amountCents() != amountCents || !booking.bookedOn().equals(day);
        if (moved && bookings.matchedToStatement(booking.id())) {
            throw FinanceRefusal.BOOKING_MATCHED_TO_STATEMENT.raise();
        }
    }

    /**
     * The latest closed financial year of an account, in and before which no booking changes any more.
     *
     * @param accountId the account
     * @return the year, empty while none is closed
     */
    public Optional<Integer> lastClosedYear(int accountId) {
        return bookings.lastClosedYear(accountId);
    }

    /**
     * Refuses a day of an account whose financial year is closed.
     *
     * @param account the account
     * @param day     the day
     */
    void requireOpenYear(FinanceAccount account, LocalDate day) {
        openYearOf(account, day);
    }

    /**
     * Refuses a donation a receipt confirms. Checked again under the account's lock, which issuing a receipt
     * takes too, so a receipt and a change never pass each other.
     */
    private void requireUnconfirmed(FinanceBooking booking) {
        if (bookings.confirmedByReceipt(booking.id())) throw FinanceRefusal.BOOKING_CONFIRMED_BY_RECEIPT.raise();
    }

    private static Map<String, Object> openingFields(AccountOpening opening) {
        var fields = new LinkedHashMap<String, Object>();
        fields.put(
                "openingOn",
                opening.openingOn() == null ? null : opening.openingOn().toString());
        fields.put("openingCents", opening.balanceCents());
        return fields;
    }

    private static FinanceAccount keptBooks(ReadableAccount readable) {
        if (!readable.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        return readable.account();
    }

    private static FinanceAccount keptWhole(ReadableAccount readable) {
        if (!readable.whole()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        return keptBooks(readable);
    }

    /**
     * The fund a booking on an account goes to: the fund named, else the one the caller is narrowed to, else the
     * first fund. The people of one fund book on that fund only.
     *
     * @param readable  the account as the caller keeps its books
     * @param named     the fund the booking names, or null
     * @param newOnFund whether the booking newly lands on the fund, which an archived fund refuses
     * @return the fund
     */
    private int fundFor(ReadableAccount readable, @Nullable Integer named, boolean newOnFund) {
        var fund = access.fundNamed(readable.account().id(), named != null ? named : readable.fundId());
        if (!readable.whole() && !Objects.equals(readable.fundId(), fund.id())) {
            throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        }
        if (newOnFund && fund.archived()) throw FinanceRefusal.FUND_ARCHIVED.raise();
        return fund.id();
    }

    private static BookingDraft withFund(BookingDraft draft, @Nullable Integer fundId) {
        return new BookingDraft(
                draft.bookedOn(),
                draft.amountCents(),
                draft.categoryId(),
                draft.counterpartyId(),
                draft.memberId(),
                draft.counterpartyName(),
                draft.purpose(),
                fundId);
    }

    private FinanceAccount account(int accountId) {
        return accounts.findById(accountId).orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
    }

    private List<FinanceBooking> affectedBy(FinanceBooking booking) {
        UUID transferId = booking.transferId();
        return transferId == null ? List.of(booking) : bookings.findTransfer(booking.stationId(), transferId);
    }

    private void lockBoth(FinanceAccount first, FinanceAccount second) {
        bookings.lockAccount(Math.min(first.id(), second.id()));
        bookings.lockAccount(Math.max(first.id(), second.id()));
    }

    private FinanceBooking book(
            FinanceAccount account,
            @Nullable Integer fundId,
            LocalDate day,
            long amount,
            String purpose,
            UUID transferId,
            ChangeActor actor) {
        int year = openYearOf(account, day);
        var booking = new FinanceBooking(
                0,
                account.stationId(),
                account.id(),
                fundId,
                year,
                bookings.nextNumber(account.id(), year),
                day,
                amount,
                null,
                null,
                null,
                "",
                purpose,
                transferId,
                actor.memberId(),
                Instant.EPOCH,
                Instant.EPOCH);
        return bookings.create(booking);
    }

    private FinanceBooking moved(
            FinanceBooking existing, FinanceAccount account, LocalDate day, long amount, String purpose) {
        int year = openYearOf(account, day);
        int number = year == existing.year() ? existing.number() : bookings.nextNumber(account.id(), year);
        return new FinanceBooking(
                existing.id(),
                existing.stationId(),
                existing.accountId(),
                existing.fundId(),
                year,
                number,
                day,
                amount,
                null,
                null,
                null,
                "",
                purpose,
                existing.transferId(),
                existing.createdBy(),
                existing.createdAt(),
                existing.updatedAt());
    }

    private LocalDate checkedTransfer(
            FinanceAccount from,
            @Nullable Integer fromFund,
            FinanceAccount to,
            @Nullable Integer toFund,
            TransferDraft draft) {
        if (from.id() == to.id() && Objects.equals(fromFund, toFund)) {
            throw FinanceRefusal.TRANSFER_SAME_ACCOUNT.raise();
        }
        if (from.archived() || to.archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        if (draft.amountCents() <= 0) throw FinanceRefusal.TRANSFER_AMOUNT_NOT_POSITIVE.raise();
        FinanceAmounts.requireWithinLimit(draft.amountCents());
        LocalDate day = draft.bookedOn();
        if (day == null) throw FinanceRefusal.BOOKING_DATE_MISSING.raise();
        requireDayInRange(day);
        return day;
    }

    private int openYearOf(FinanceAccount account, LocalDate day) {
        int year = settingsOf(account.stationId()).yearOf(day).year();
        if (bookings.isLocked(account.id(), year)) throw FinanceRefusal.YEAR_CLOSED.raise();
        return year;
    }

    private FinanceSettings settingsOf(int stationId) {
        return categories.settings(stationId);
    }

    private FinanceBooking checked(
            ReadableAccount readable, BookingDraft draft, boolean newCategory, boolean newOnFund) {
        var account = readable.account();
        Integer fundId = fundFor(readable, draft.fundId(), newOnFund);
        if (draft.amountCents() == 0) throw FinanceRefusal.BOOKING_AMOUNT_ZERO.raise();
        FinanceAmounts.requireWithinLimit(draft.amountCents());
        LocalDate day = draft.bookedOn();
        if (day == null) throw FinanceRefusal.BOOKING_DATE_MISSING.raise();
        requireDayInRange(day);
        Integer categoryId = draft.categoryId();
        if (categoryId == null) throw FinanceRefusal.BOOKING_CATEGORY_MISSING.raise();
        var category = categories
                .findById(categoryId)
                .filter(found -> found.stationId() == account.stationId())
                .orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
        if (newCategory && category.archived()) throw FinanceRefusal.BOOKING_CATEGORY_ARCHIVED.raise();
        boolean income = draft.amountCents() > 0;
        if ((income && category.direction() == CategoryDirection.EXPENSE)
                || (!income && category.direction() == CategoryDirection.INCOME)) {
            throw FinanceRefusal.BOOKING_CATEGORY_DIRECTION.raise();
        }
        Integer counterpartyId = draft.counterpartyId();
        Integer memberId = draft.memberId();
        String name = payees.nameOf(account.stationId(), counterpartyId, memberId, draft.counterpartyName());
        return new FinanceBooking(
                0,
                account.stationId(),
                account.id(),
                fundId,
                0,
                0,
                day,
                draft.amountCents(),
                category.id(),
                counterpartyId,
                memberId,
                name,
                checkedPurpose(draft.purpose()),
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH);
    }

    private static String checkedPurpose(@Nullable String typed) {
        String purpose = Texts.strip(typed);
        if (purpose.length() > PURPOSE_LIMIT) throw FinanceRefusal.BOOKING_PURPOSE_TOO_LONG.raise();
        return purpose;
    }

    /**
     * Refuses a financial year far outside any the books are kept for.
     *
     * @param year the financial year
     */
    public static void requireYearInRange(int year) {
        if (year < FIRST_YEAR || year > LAST_YEAR) throw FinanceRefusal.FINANCIAL_YEAR_INVALID.raise();
    }

    private static void requireDayInRange(LocalDate day) {
        if (day.getYear() < FIRST_YEAR || day.getYear() > LAST_YEAR) {
            throw FinanceRefusal.BOOKING_DATE_OUT_OF_RANGE.raise();
        }
    }

    private LocalDate today(int stationId) {
        return StationFormat.today(stations.findById(stationId).orElse(null));
    }

    private void requireAfterOpening(FinanceAccount account, LocalDate day) {
        LocalDate opening = accounts.openingOf(account.id()).openingOn();
        if (opening != null && day.isBefore(opening)) throw FinanceRefusal.BOOKING_BEFORE_OPENING.raise();
    }

    private static FinanceBooking withNumber(
            FinanceBooking booking, int year, int number, @Nullable Integer createdBy) {
        return new FinanceBooking(
                booking.id(),
                booking.stationId(),
                booking.accountId(),
                booking.fundId(),
                year,
                number,
                booking.bookedOn(),
                booking.amountCents(),
                booking.categoryId(),
                booking.counterpartyId(),
                booking.memberId(),
                booking.counterpartyName(),
                booking.purpose(),
                booking.transferId(),
                createdBy,
                booking.createdAt(),
                booking.updatedAt());
    }

    private static FinanceBooking withId(FinanceBooking changed, FinanceBooking existing) {
        return new FinanceBooking(
                existing.id(),
                existing.stationId(),
                existing.accountId(),
                changed.fundId(),
                changed.year(),
                changed.number(),
                changed.bookedOn(),
                changed.amountCents(),
                changed.categoryId(),
                changed.counterpartyId(),
                changed.memberId(),
                changed.counterpartyName(),
                changed.purpose(),
                existing.transferId(),
                existing.createdBy(),
                existing.createdAt(),
                existing.updatedAt());
    }

    /**
     * The financial year it is today at the caller's station.
     *
     * @param session the caller
     * @return the year, named after the calendar year it starts in
     */
    public int currentYear(StationSession session) {
        var today = StationFormat.today(stations.findById(session.stationId()).orElse(null));
        return settingsOf(session.stationId()).yearOf(today).year();
    }
}
