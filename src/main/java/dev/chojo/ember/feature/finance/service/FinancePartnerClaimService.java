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
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.PaymentReference;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimSync;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimSyncResult;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteCollectedPayment;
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
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The dues a partner station collects on an account of this station, kept here as copies of its claims.
 *
 * <p>The partner station sends the open dues of a plan: the reference each member pays with, the amount and the
 * purpose, nothing about the member. Each becomes a claim here, paid into the shared fund or the first fund of a whole
 * account, with the category the partner chose, checked here. A copy the partner no longer sends goes, or, with
 * payments, is let go and keeps them. A copy is paid like any claim, by hand or from a statement by its reference; its
 * payments and their undos are queued in the same transaction and reported to the partner station by a sweep until it
 * has them. Reports depend on the partnership and the shared finances only, not on the account still being shared.
 */
@Singleton
public class FinancePartnerClaimService implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(FinancePartnerClaimService.class);
    private static final Duration SWEEP = Duration.ofMinutes(5);
    private static final int NAME_LIMIT = 200;
    private static final int PURPOSE_LIMIT = 300;
    private static final int ENTRY_LIMIT = 10_000;

    private final FinanceClaimRepository claims;
    private final FinanceClaimService claimService;
    private final FinanceBookingService bookings;
    private final FinanceCategoryService categories;
    private final FinanceFundRepository funds;
    private final FederationRepository federation;
    private final FederationTransport transport;
    private final Consumer<Runnable> soon;

    /**
     * Creates the service with reports sent on the scheduler's lane.
     *
     * @param claims       the claims
     * @param claimService the claim payments
     * @param bookings     the bookings, for the account lock
     * @param categories the categories, to check the partner's choice
     * @param funds      the funds, for the first fund of a whole account
     * @param federation the partner stations
     * @param transport  the transport reports go over
     * @param scheduler  the scheduler
     */
    @Inject
    public FinancePartnerClaimService(
            FinanceClaimRepository claims,
            FinanceClaimService claimService,
            FinanceBookingService bookings,
            FinanceCategoryService categories,
            FinanceFundRepository funds,
            FederationRepository federation,
            FederationTransport transport,
            TaskScheduler scheduler) {
        this(
                claims,
                claimService,
                bookings,
                categories,
                funds,
                federation,
                transport,
                scheduler.lane("finance-partner-claim-reports")::submit);
    }

    /**
     * Creates the service with reports sent where given.
     *
     * @param claims       the claims
     * @param claimService the claim payments
     * @param bookings     the bookings, for the account lock
     * @param categories the categories, to check the partner's choice
     * @param funds      the funds, for the first fund of a whole account
     * @param federation the partner stations
     * @param transport  the transport reports go over
     * @param soon       where a report run is handed to
     */
    public FinancePartnerClaimService(
            FinanceClaimRepository claims,
            FinanceClaimService claimService,
            FinanceBookingService bookings,
            FinanceCategoryService categories,
            FinanceFundRepository funds,
            FederationRepository federation,
            FederationTransport transport,
            Consumer<Runnable> soon) {
        this.claims = claims;
        this.claimService = claimService;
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
                "finance-partner-claim-reports", Schedule.fixedDelay(SWEEP, SWEEP), () -> soon.accept(this::report)));
    }

    /**
     * Takes the open dues of a partner station's plan as the copies on an account here. A reference another claim on
     * the account carries is refused and named in the answer, so the partner draws it again.
     *
     * @param partnerId    the partner station
     * @param account      the shared account
     * @param sharedFundId the fund shared with the partner, or null for a whole account
     * @param remotePlanId the partner's plan
     * @param request      the open dues
     * @return the dues whose reference is taken here
     */
    public RemoteClaimSyncResult sync(
            int partnerId,
            FinanceAccount account,
            @Nullable Integer sharedFundId,
            int remotePlanId,
            RemoteClaimSync request) {
        int categoryId = categories
                .requireUsable(
                        account.stationId(),
                        request.categoryId(),
                        CategoryDirection.INCOME,
                        null,
                        FinanceRefusal.BOOKING_CATEGORY_DIRECTION)
                .id();
        int fundId = sharedFundId != null ? sharedFundId : firstFund(account);
        String planName = Texts.strip(request.planName());
        var entries = Objects.requireNonNullElse(request.entries(), List.<RemoteFinanceRoutes.RemoteClaimEntry>of());
        if (planName.length() > NAME_LIMIT || entries.size() > ENTRY_LIMIT) {
            throw FinanceRefusal.EXPECTED_PAYMENT_INVALID.raise();
        }
        entries.forEach(FinancePartnerClaimService::requireValid);
        String partnerName = federation
                .findPartnerById(partnerId)
                .map(partner -> Objects.requireNonNullElse(partner.partnerStationName(), ""))
                .orElse("");
        var taken = new ArrayList<Integer>();
        Transactions.run(() -> {
            bookings.lockAccount(account.id());
            var listed = new ArrayList<Integer>();
            for (var entry : entries) {
                if (claims.referenceTaken(account.id(), entry.reference(), partnerId, entry.entryId())) {
                    taken.add(entry.entryId());
                    continue;
                }
                claims.upsertCopy(new FinanceClaimRepository.Copy(
                        account.stationId(),
                        partnerId,
                        entry.entryId(),
                        remotePlanId,
                        account.id(),
                        fundId,
                        categoryId,
                        entry.amountCents(),
                        partnerName,
                        planName,
                        entry.reference(),
                        Objects.requireNonNullElse(entry.purpose(), "")));
                listed.add(entry.entryId());
            }
            claims.dropCopiesBut(partnerId, remotePlanId, listed);
        });
        log.info(
                "Partner {} has {} dues of plan {} copied on account {}, {} reference(s) taken",
                partnerId,
                entries.size() - taken.size(),
                remotePlanId,
                account.id(),
                taken.size());
        return new RemoteClaimSyncResult(List.copyOf(taken));
    }

    /**
     * The copy of a partner station's dues entry on an account, as the people of the partner station address it,
     * since they know their entry and not the claim here.
     *
     * @param account   the shared account
     * @param partnerId the partner station
     * @param entryId   its dues entry
     * @return the copy
     */
    public FinanceClaim requireCopy(ReadableAccount account, int partnerId, int entryId) {
        return claims.findCopy(partnerId, entryId)
                .filter(copy ->
                        Objects.equals(copy.accountId(), account.account().id()))
                .filter(copy -> inReach(account, copy))
                .orElseThrow(FinanceRefusal.EXPECTED_PAYMENT_NOT_HERE::raise);
    }

    /**
     * Pays a copy on the shared account, as the people of the partner station or a bookkeeper here do, and reports it
     * once the payment is committed.
     *
     * @param actor       who pays
     * @param account     the shared account
     * @param copy        the copy
     * @param amountCents what was paid, everything still owed when left out
     * @param paidOn      the day the money moved, the station's today when left out
     * @param purpose     what the statement shows, the copy's purpose when left out
     * @return the booking that paid on it
     */
    public FinanceBooking payCopy(
            ChangeActor actor,
            ReadableAccount account,
            FinanceClaim copy,
            @Nullable Long amountCents,
            @Nullable LocalDate paidOn,
            @Nullable String purpose) {
        var booking = claimService.payOn(actor, account, copy.id(), amountCents, paidOn, purpose);
        Transactions.afterCommit(this::reportSoon);
        return booking;
    }

    /**
     * Takes a payment of a copy back and reports the undo once it is committed.
     *
     * @param actor     who takes it back
     * @param account   the shared account, whose books the caller keeps
     * @param copy      the copy
     * @param bookingId the booking that paid on it
     */
    public void undoCopy(ChangeActor actor, ReadableAccount account, FinanceClaim copy, int bookingId) {
        if (!account.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        claimService.undoOn(actor, copy, bookingId);
        Transactions.afterCommit(this::reportSoon);
    }

    /**
     * A partner station's copy on an account, as the bookkeepers here address it.
     *
     * @param account the account
     * @param claimId the copy
     * @return the copy
     */
    public FinanceClaim requireCopy(ReadableAccount account, int claimId) {
        return claims.findById(claimId)
                .filter(copy -> copy.originPartnerId() != null)
                .filter(copy ->
                        Objects.equals(copy.accountId(), account.account().id()))
                .filter(copy -> inReach(account, copy))
                .orElseThrow(FinanceRefusal.EXPECTED_PAYMENT_NOT_HERE::raise);
    }

    /** Sends the queued reports soon, as after a payment, rather than waiting for the sweep. */
    public void reportSoon() {
        soon.accept(this::report);
    }

    /**
     * Sends every queued report to its partner station, in the order they happened, and forgets the ones delivered.
     * A partner station that no longer has the dues entry takes no report, which is forgotten; any other failure keeps
     * it and every later report to that partner for the next sweep, so an undo never overtakes its payment.
     */
    public void report() {
        var held = new HashSet<Integer>();
        for (var report : claims.pendingReports()) {
            if (held.contains(report.partnerId())) continue;
            var body = new RemoteCollectedPayment(
                    report.ref(),
                    report.bookingId(),
                    report.undone() ? 1 : report.amountCents(),
                    report.paidOn(),
                    report.undone());
            if (send(report.partnerId(), body)) claims.forgetReport(report.id());
            else held.add(report.partnerId());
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

    private static void requireValid(RemoteFinanceRoutes.RemoteClaimEntry entry) {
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

    private int firstFund(FinanceAccount account) {
        return funds.findByAccount(account.id()).stream()
                .findFirst()
                .map(FinanceFund::id)
                .orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
    }

    private static boolean inReach(ReadableAccount account, FinanceClaim copy) {
        Integer only = account.fundId();
        return only == null || only.equals(copy.fundId());
    }
}
