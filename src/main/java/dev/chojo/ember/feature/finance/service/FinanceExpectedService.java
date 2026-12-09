/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceExpectedPayment;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.PaymentReference;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceExpectedRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteCollectedPayment;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteExpectedResult;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteExpectedSync;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.lifecycle.TaskSource;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The payments partner stations expect on accounts of this station, which keeps them. A partner collecting dues on a
 * shared account or fund sends the open dues of a plan whole; this station books what arrives with their references
 * on the account, with the category the partner named, and reports every payment and every undo back.
 *
 * <p>A reference is unique on the account it is paid into: one already carried by open dues of this station or
 * expected by another partner is reported as taken, and the partner draws a new one.
 *
 * <p>Reports go out on a serial lane right after each change, and a sweep sends again whatever did not arrive, so a
 * partner that was unreachable learns of its payments once it answers. A payment is always sent before an undo that
 * came after it, and the partner takes either twice without harm.
 */
@Singleton
public class FinanceExpectedService implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(FinanceExpectedService.class);
    private static final Duration SWEEP = Duration.ofMinutes(5);
    private static final int NAME_LIMIT = 200;
    private static final int PURPOSE_LIMIT = 300;
    private static final int ENTRY_LIMIT = 10_000;

    private final FinanceExpectedRepository expected;
    private final FinanceBookingService bookings;
    private final FinanceCategoryRepository categories;
    private final FinanceFundRepository funds;
    private final FederationRepository federation;
    private final FederationTransport transport;
    private final Consumer<Runnable> soon;

    @Inject
    public FinanceExpectedService(
            FinanceExpectedRepository expected,
            FinanceBookingService bookings,
            FinanceCategoryRepository categories,
            FinanceFundRepository funds,
            FederationRepository federation,
            FederationTransport transport,
            TaskScheduler scheduler) {
        this(
                expected,
                bookings,
                categories,
                funds,
                federation,
                transport,
                scheduler.lane("finance-expected-reports")::submit);
    }

    /**
     * Builds the service with its own way of running reports soon, so a test can run them on the calling thread.
     *
     * @param expected   the expected payments
     * @param bookings   the bookings
     * @param categories the categories
     * @param funds      the funds
     * @param federation the partners
     * @param transport  how partners are reached
     * @param soon       runs a report soon, in order
     */
    public FinanceExpectedService(
            FinanceExpectedRepository expected,
            FinanceBookingService bookings,
            FinanceCategoryRepository categories,
            FinanceFundRepository funds,
            FederationRepository federation,
            FederationTransport transport,
            Consumer<Runnable> soon) {
        this.expected = expected;
        this.bookings = bookings;
        this.categories = categories;
        this.funds = funds;
        this.federation = federation;
        this.transport = transport;
        this.soon = soon;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "finance-expected-reports", Schedule.fixedDelay(SWEEP, SWEEP), () -> soon.accept(this::report)));
    }

    /**
     * Takes the open dues of one plan of a partner as the payments expected for it, in place of what it expected
     * before. Dues no longer listed are let go, except where something was paid on them already.
     *
     * @param partnerId    this station's partner row of the collecting station
     * @param account      the shared account the dues are paid into
     * @param sharedFundId the fund shared on its own, or null where the whole account is shared
     * @param remotePlanId the plan at the partner
     * @param request      the plan's open dues
     * @return the entries whose reference is taken on the account
     */
    public RemoteExpectedResult sync(
            int partnerId,
            FinanceAccount account,
            @Nullable Integer sharedFundId,
            int remotePlanId,
            RemoteExpectedSync request) {
        int categoryId = checkedCategory(account.stationId(), request.categoryId());
        Integer fundId = sharedFundId != null ? sharedFundId : firstFund(account);
        String planName = Texts.strip(request.planName());
        var entries = Objects.requireNonNullElse(request.entries(), List.<RemoteFinanceRoutes.RemoteExpectedEntry>of());
        if (planName.length() > NAME_LIMIT || entries.size() > ENTRY_LIMIT) {
            throw FinanceRefusal.EXPECTED_PAYMENT_INVALID.raise();
        }
        for (var entry : entries) {
            if (entry.purpose() != null && entry.purpose().length() > PURPOSE_LIMIT) {
                throw FinanceRefusal.EXPECTED_PAYMENT_INVALID.raise();
            }
            if (entry.reference() == null || !PaymentReference.valid(entry.reference())) {
                throw FinanceRefusal.EXPECTED_PAYMENT_INVALID.raise();
            }
            if (entry.amountCents() <= 0 || entry.amountCents() > FinanceAmounts.LIMIT_CENTS) {
                throw FinanceRefusal.EXPECTED_PAYMENT_INVALID.raise();
            }
        }
        var taken = new ArrayList<Integer>();
        Transactions.run(() -> {
            bookings.lockAccount(account.id());
            var listed = new ArrayList<Integer>();
            for (var entry : entries) {
                if (expected.referenceTaken(account.id(), entry.reference(), partnerId, entry.entryId())) {
                    taken.add(entry.entryId());
                    continue;
                }
                expected.upsert(
                        partnerId,
                        account.id(),
                        fundId,
                        categoryId,
                        remotePlanId,
                        entry.entryId(),
                        planName,
                        entry.reference(),
                        entry.amountCents(),
                        Objects.requireNonNullElse(entry.purpose(), ""));
                listed.add(entry.entryId());
            }
            expected.dropAllBut(partnerId, remotePlanId, listed);
        });
        log.info(
                "Partner {} expects {} payment(s) of plan {} on account {}, {} reference(s) taken",
                partnerId,
                entries.size() - taken.size(),
                remotePlanId,
                account.id(),
                taken.size());
        return new RemoteExpectedResult(List.copyOf(taken));
    }

    /**
     * The payments partners expect on an account.
     *
     * @param account the account, as the caller reads it
     * @return the expected payments, open ones first; a reader of one fund sees that fund's only
     */
    public List<FinanceExpectedPayment> expectedOn(ReadableAccount account) {
        return expected.findOn(account.account().id()).stream()
                .filter(payment -> inReach(account, payment))
                .toList();
    }

    /**
     * An expected payment on an account the caller reads.
     *
     * @param account    the account, as the caller reads it
     * @param expectedId the expected payment
     * @return it
     */
    public FinanceExpectedPayment requireOn(ReadableAccount account, int expectedId) {
        return expected.findById(expectedId)
                .filter(payment -> payment.accountId() == account.account().id())
                .filter(payment -> inReach(account, payment))
                .orElseThrow(FinanceRefusal.EXPECTED_PAYMENT_NOT_HERE::raise);
    }

    /**
     * The payment a partner expects for one of its dues entries, on the shared account it collects on.
     *
     * @param account       the shared account, as the partner reaches it
     * @param partnerId     this station's partner row of the collecting station
     * @param remoteEntryId the entry at the partner
     * @return it
     */
    public FinanceExpectedPayment requireOfPartner(ReadableAccount account, int partnerId, int remoteEntryId) {
        return expected.findByEntry(partnerId, remoteEntryId)
                .filter(payment -> payment.accountId() == account.account().id())
                .filter(payment -> inReach(account, payment))
                .orElseThrow(FinanceRefusal.EXPECTED_PAYMENT_NOT_HERE::raise);
    }

    /**
     * The open expected payments on an account whose references a purpose carries.
     *
     * @param accountId  the account
     * @param references the references found
     * @return the expected payments
     */
    List<FinanceExpectedPayment> openByReferences(int accountId, List<String> references) {
        return expected.findOpenByReferences(accountId, references);
    }

    /**
     * Books a payment a partner expects. The caller sends the report with {@link #reportSoon()} once its
     * transaction is through.
     *
     * @param account     the account, whose books the caller keeps
     * @param payment     the expected payment, on that account
     * @param paidOn      the day the money came in, today where left out
     * @param amountCents what came in, everything still missing where left out
     * @param purpose     what the statement shows, the reference and plan where left out
     * @param actor       who books
     * @return the booking
     */
    public FinanceBooking payOn(
            ReadableAccount account,
            FinanceExpectedPayment payment,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose,
            ChangeActor actor) {
        if (!account.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        requireOn(account, payment.id());
        var booking = Transactions.call(() -> {
            bookings.lockAccount(payment.accountId());
            var current = expected.findById(payment.id()).orElseThrow(FinanceRefusal.EXPECTED_PAYMENT_NOT_HERE::raise);
            if (!current.open() || current.missingCents() == 0) throw FinanceRefusal.DUES_NOT_OPEN.raise();
            long amount = amountCents == null ? current.missingCents() : amountCents;
            if (amount <= 0) throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
            if (amount > current.missingCents()) throw FinanceRefusal.DUES_OVERPAID.raise();
            String text =
                    purpose == null || purpose.isBlank() ? current.reference() + " " + current.planName() : purpose;
            var draft = new BookingDraft(
                    paidOn,
                    amount,
                    current.categoryId(),
                    null,
                    null,
                    Objects.requireNonNullElse(current.partnerName(), current.planName()),
                    text,
                    current.fundId());
            var created = bookings.createForPlan(account, draft, actor);
            expected.addBooking(created.id(), current.id());
            return created;
        });
        log.info("Booked {} as a payment partner {} expects ({})", booking.id(), payment.partnerId(), payment.id());
        return booking;
    }

    /**
     * Takes back a booking that paid an expected payment. The caller sends the report with {@link #reportSoon()} once
     * its transaction is through.
     *
     * @param account   the account, whose books the caller keeps
     * @param payment   the expected payment, on that account
     * @param bookingId the booking that paid it
     * @param actor     who takes it back
     */
    public void undoOn(ReadableAccount account, FinanceExpectedPayment payment, int bookingId, ChangeActor actor) {
        if (!account.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        requireOn(account, payment.id());
        boolean paysIt = expected.expectedPaidBy(bookingId)
                .filter(found -> found == payment.id())
                .isPresent();
        if (!paysIt) throw FinanceRefusal.BOOKING_NOT_HERE.raise();
        Transactions.run(() -> {
            bookings.lockAccount(payment.accountId());
            expected.recordUndo(payment.partnerId(), payment.remoteEntryId(), bookingId);
            bookings.removePayment(bookingId, actor);
        });
        log.info("Took back payment {} partner {} expected ({})", bookingId, payment.partnerId(), payment.id());
    }

    /**
     * The expected payments several bookings took.
     *
     * @param bookingIds the bookings
     * @return the expected payment each booking took, by booking
     */
    Map<Integer, Integer> expectedOfBookings(Collection<Integer> bookingIds) {
        return expected.expectedPaidBy(bookingIds);
    }

    /** Sends the reports still owed, soon and in order. */
    public void reportSoon() {
        soon.accept(this::report);
    }

    /**
     * Sends every report still owed to the partners: the payments first, then the undos. One that does not arrive is
     * sent again with the next sweep. Never lets an exception escape, so the sweep keeps running.
     */
    public void report() {
        for (var booking : expected.unreported()) {
            var payment = booking.expected();
            var body = new RemoteCollectedPayment(
                    payment.remoteEntryId(), booking.bookingId(), booking.amountCents(), booking.bookedOn(), false);
            if (send(payment.partnerId(), body)) expected.markReported(booking.bookingId());
        }
        for (var undo : expected.pendingUndos()) {
            var body = new RemoteCollectedPayment(undo.remoteEntryId(), undo.bookingId(), 1, LocalDate.now(), true);
            if (send(undo.partnerId(), body)) expected.forgetUndo(undo.id());
        }
    }

    private boolean send(int partnerId, RemoteCollectedPayment body) {
        var partner = federation.findPartnerById(partnerId);
        if (partner.isEmpty()) return false;
        try {
            transport.deliver(partner.get(), RemoteFinanceRoutes.REPORT_COLLECTED.at(), body);
            return true;
        } catch (RefusalResponse e) {
            if (e.refusal() != FinanceRefusal.COLLECTED_PAYMENT_NOT_HERE) {
                log.info("Could not report a collected payment to partner {} yet: {}", partnerId, e.getMessage());
                return false;
            }
            log.warn(
                    "Partner {} no longer has dues entry {}; its payment stays booked here only",
                    partnerId,
                    body.entryId());
            return true;
        } catch (RuntimeException e) {
            log.info("Could not report a collected payment to partner {} yet: {}", partnerId, e.getMessage());
            return false;
        }
    }

    private int checkedCategory(int stationId, int categoryId) {
        var category = categories
                .findById(categoryId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
        if (category.direction() == CategoryDirection.EXPENSE) throw FinanceRefusal.BOOKING_CATEGORY_DIRECTION.raise();
        if (category.archived()) throw FinanceRefusal.BOOKING_CATEGORY_ARCHIVED.raise();
        return category.id();
    }

    private @Nullable Integer firstFund(FinanceAccount account) {
        return funds.findByAccount(account.id()).stream()
                .findFirst()
                .map(FinanceFund::id)
                .orElse(null);
    }

    private static boolean inReach(ReadableAccount account, FinanceExpectedPayment payment) {
        Integer only = account.fundId();
        return only == null || only.equals(payment.fundId());
    }
}
