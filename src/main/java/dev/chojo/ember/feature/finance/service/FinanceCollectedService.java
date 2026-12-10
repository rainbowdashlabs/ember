/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.DuesPaid;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryRules;
import dev.chojo.ember.feature.finance.entity.DuesKind;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinancePartnerAccount;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.finance.route.FinanceDuesRoutes.FinanceDuesPaymentRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimEntry;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimSync;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimSyncResult;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteCollectedPayment;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.lifecycle.TaskSource;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Dues this station collects on an account or fund a partner station shares with it. The plan and its dues stay
 * here with the station's own members; the partner keeping the account expects the payments by reference, books them
 * and reports them back.
 *
 * <p>After every change of such a plan or its dues, the open dues go to the partner whole. A reference the partner
 * finds taken on its account is drawn again here and the plan is sent once more. A plan that did not reach the
 * partner stays marked and is sent again by a sweep.
 *
 * <p>Payments by hand go to the partner through the share, which books them on its account; the booking counts here
 * as soon as the partner answers, and again when its report arrives, which changes nothing.
 */
@Singleton
public class FinanceCollectedService implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(FinanceCollectedService.class);
    private static final Duration SWEEP = Duration.ofMinutes(5);
    private static final int REDRAWS = 3;

    private final FinanceDuesRepository dues;
    private final FinancePartnerRepository partnerAccounts;
    private final FederationRepository federation;
    private final FederationService federationService;
    private final FederationTransport transport;
    private final Consumer<Runnable> soon;
    private final DomainEventBus eventBus;

    @Inject
    public FinanceCollectedService(
            FinanceDuesRepository dues,
            FinancePartnerRepository partnerAccounts,
            FederationRepository federation,
            FederationService federationService,
            FederationTransport transport,
            DomainEventBus eventBus,
            TaskScheduler scheduler) {
        this(
                dues,
                partnerAccounts,
                federation,
                federationService,
                transport,
                eventBus,
                scheduler.lane("finance-collected-syncs")::submit);
    }

    /**
     * Builds the service with its own way of sending plans soon, so a test can send them on the calling thread.
     *
     * @param dues              the dues
     * @param partnerAccounts   the partners' accounts as this station knows them
     * @param federation        the partners
     * @param federationService the partners' switches
     * @param transport         how partners are reached
     * @param eventBus          where members are told their dues are paid
     * @param soon              runs a sync soon, in order
     */
    public FinanceCollectedService(
            FinanceDuesRepository dues,
            FinancePartnerRepository partnerAccounts,
            FederationRepository federation,
            FederationService federationService,
            FederationTransport transport,
            DomainEventBus eventBus,
            Consumer<Runnable> soon) {
        this.dues = dues;
        this.partnerAccounts = partnerAccounts;
        this.federation = federation;
        this.federationService = federationService;
        this.transport = transport;
        this.soon = soon;
        this.eventBus = eventBus;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "finance-collected-syncs", Schedule.fixedDelay(SWEEP, SWEEP), () -> soon.accept(this::sweep)));
    }

    /**
     * Marks a plan's open dues as owed to the partner it is collected by, and sends them soon. Nothing happens for a
     * plan paid into an own account.
     *
     * @param plan the plan that changed, or whose dues changed
     */
    void changed(FinanceDuesPlan plan) {
        if (plan.partnerAccountId() == null) return;
        dues.setSyncPending(plan.id(), true);
        soon.accept(() -> sync(plan.stationId(), plan.id()));
    }

    /** Sends every plan whose dues have not reached their partner yet. Never lets an exception escape. */
    public void sweep() {
        for (var pending : dues.pendingSyncs()) sync(pending.stationId(), pending.planId());
    }

    /**
     * Sends the open dues of one plan to the partner it is collected by, drawing new references for those the
     * partner finds taken. A plan that does not get through stays marked for the next sweep.
     *
     * @param stationId the plan's station
     * @param planId    the plan
     */
    public void sync(int stationId, int planId) {
        try {
            for (int round = 0; round <= REDRAWS; round++) {
                var plan = dues.findPlan(stationId, planId).orElse(null);
                Integer partnerAccountId = plan == null ? null : plan.partnerAccountId();
                Integer partnerCategoryId = plan == null ? null : plan.partnerCategoryId();
                if (plan == null || partnerAccountId == null || partnerCategoryId == null) return;
                var mirror = partnerAccounts.findAccount(partnerAccountId).orElse(null);
                var partner = mirror == null
                        ? null
                        : federation.findPartnerById(mirror.partnerId()).orElse(null);
                if (mirror == null || partner == null) return;
                var open = openOf(planId);
                var result = transport.send(
                        partner,
                        RemoteFinanceRoutes.SYNC_CLAIMS.at(mirror.remoteUid(), planId),
                        new RemoteClaimSync(partnerCategoryId, plan.name(), open),
                        RemoteClaimSyncResult.class);
                if (result.takenEntryIds().isEmpty()) {
                    dues.setSyncPending(planId, false);
                    return;
                }
                var sent = open.stream().map(RemoteClaimEntry::entryId).collect(Collectors.toSet());
                var taken =
                        result.takenEntryIds().stream().filter(sent::contains).toList();
                if (taken.isEmpty()) {
                    log.warn("Partner of dues plan {} named references taken that were not sent", planId);
                    dues.setSyncPending(planId, false);
                    return;
                }
                Transactions.run(() -> taken.forEach(entryId -> dues.redrawReference(planId, entryId)));
            }
            log.warn("References of dues plan {} kept clashing at the partner; sent again later", planId);
        } catch (RuntimeException e) {
            log.info("Dues plan {} did not reach its partner yet: {}", planId, e.getMessage());
        }
    }

    private List<RemoteClaimEntry> openOf(int planId) {
        return dues.findEntries(planId).stream()
                .filter(entry -> entry.status() == DuesStatus.OPEN)
                .map(entry -> new RemoteClaimEntry(
                        entry.id(), entry.reference(), entry.amountCents(), FinanceDuesService.purposeOf(entry)))
                .toList();
    }

    /**
     * Takes a payment, or its undo, the partner keeping the account reports for dues this station collects there.
     *
     * @param partner the reporting partner
     * @param report  the payment
     */
    public void report(ServingPartner partner, RemoteCollectedPayment report) {
        if (partner.row().status() != FederationPartner.FederationStatus.ACTIVE
                || !federationService.hasCapability(partner.row(), CapabilityType.FINANCE_SHARE, Direction.IMPORT)) {
            throw FinanceRefusal.FINANCE_NOT_SHARED.raise();
        }
        var entry = dues.findEntry(partner.servingStationId(), report.entryId())
                .orElseThrow(FinanceRefusal.COLLECTED_PAYMENT_NOT_HERE::raise);
        var mirror = mirrorOf(entry).orElseThrow(FinanceRefusal.COLLECTED_PAYMENT_NOT_HERE::raise);
        if (mirror.partnerId() != partner.partnerId()) throw FinanceRefusal.COLLECTED_PAYMENT_NOT_HERE.raise();
        if (report.undone()) {
            dues.removeReportedPayment(entry.id(), report.bookingId());
            log.info("Partner {} took back payment {} of dues {}", partner.partnerId(), report.bookingId(), entry.id());
            return;
        }
        if (report.amountCents() <= 0 || report.paidOn() == null) {
            throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
        }
        FinanceAmounts.requireWithinLimit(report.amountCents());
        boolean paidBefore = entry.status() == DuesStatus.PAID;
        dues.addReportedPayment(entry.id(), report.bookingId(), report.amountCents(), report.paidOn());
        if (!paidBefore) announcePaid(partner.servingStationId(), entry);
        log.info("Partner {} reported payment {} of dues {}", partner.partnerId(), report.bookingId(), entry.id());
    }

    /**
     * Books a payment of dues collected on a partner's account, through the share: the partner books it on its
     * account and it counts here at once.
     *
     * @param session     the caller, who keeps the books of the partner's account here
     * @param entry       the entry
     * @param paidOn      the day the money came in, today where left out
     * @param amountCents what came in, everything still owed where left out
     * @param purpose     what the statement shows, the plan's name where left out
     * @return the partner's booking
     */
    FinanceBooking pay(
            StationSession session,
            FinanceDuesEntry entry,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {
        if (entry.status() != DuesStatus.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
        var target = reach(entry);
        var booking = FederatedFinanceService.call(() -> transport.send(
                target.partner(),
                RemoteFinanceRoutes.PAY_PARTNER_COPY.at(target.mirror().remoteUid(), entry.id()),
                FederatedFinanceService.acting(session, new FinanceDuesPaymentRequest(paidOn, amountCents, purpose)),
                FinanceBooking.class));
        boolean paidBefore = dues.findEntry(entry.stationId(), entry.id())
                .map(current -> current.status() == DuesStatus.PAID)
                .orElse(false);
        dues.addReportedPayment(entry.id(), booking.id(), booking.amountCents(), booking.bookedOn());
        if (!paidBefore) announcePaid(entry.stationId(), entry);
        log.info(
                "Paid dues {} through partner {}: booking {}",
                entry.id(),
                target.partner().id(),
                booking.id());
        return booking;
    }

    /**
     * Takes back a payment of dues collected on a partner's account, through the share.
     *
     * @param session   the caller, who keeps the books of the partner's account here
     * @param entry     the entry
     * @param bookingId the partner's booking that paid it
     */
    void undo(StationSession session, FinanceDuesEntry entry, int bookingId) {
        var target = reach(entry);
        FederatedFinanceService.call(() -> {
            transport.deliver(
                    target.partner(),
                    RemoteFinanceRoutes.UNDO_PARTNER_COPY_PAYMENT.at(
                            target.mirror().remoteUid(), entry.id(), bookingId),
                    FederatedFinanceService.acting(session, null));
            return true;
        });
        dues.removeReportedPayment(entry.id(), bookingId);
        log.info(
                "Took back payment {} of dues {} through partner {}",
                bookingId,
                entry.id(),
                target.partner().id());
    }

    /**
     * Refuses a partner's account the partner no longer lists as shared, and a category of the partner that its
     * payments cannot be booked on: one the partner does not keep, one for spending only, or one archived.
     *
     * @param partnerAccountId the partner's account as this station knows it
     * @param categoryId       the partner's category
     */
    void requireCategory(int partnerAccountId, int categoryId) {
        var target = reach(partnerAccountId);
        var listed = FederatedFinanceService.call(() -> transport.getList(
                target.partner(),
                RemoteFinanceRoutes.LIST_ACCOUNTS.at(),
                RemoteFinanceRoutes.RemoteFinanceAccount.class));
        boolean shared = listed.stream()
                .anyMatch(account -> account.uid().equals(target.mirror().remoteUid())
                        && account.level().books());
        if (!shared) throw FinanceRefusal.DUES_TARGET_GONE.raise();
        var settings = FederatedFinanceService.call(() -> transport.get(
                target.partner(),
                RemoteFinanceRoutes.GET_SETTINGS.at(),
                RemoteFinanceRoutes.RemoteFinanceSettings.class));
        var category = settings.categories().stream()
                .filter(found -> found.id() == categoryId)
                .findFirst()
                .orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
        if (!CategoryRules.fits(category.direction(), CategoryDirection.INCOME)) {
            throw FinanceRefusal.BOOKING_CATEGORY_DIRECTION.raise();
        }
        if (!CategoryRules.open(category.id(), category.archived(), null)) {
            throw FinanceRefusal.BOOKING_CATEGORY_ARCHIVED.raise();
        }
    }

    /**
     * Tells the partner a plan is gone, so it expects none of its payments any more. Refused while the partner does
     * not answer, so no payment arrives there for dues that are no longer here.
     *
     * @param plan the plan about to be removed
     */
    void withdraw(FinanceDuesPlan plan) {
        Integer partnerAccountId = plan.partnerAccountId();
        Integer categoryId = plan.partnerCategoryId();
        if (partnerAccountId == null || categoryId == null) return;
        var target = reach(partnerAccountId);
        FederatedFinanceService.call(() -> transport.send(
                target.partner(),
                RemoteFinanceRoutes.SYNC_CLAIMS.at(target.mirror().remoteUid(), plan.id()),
                new RemoteClaimSync(categoryId, plan.name(), List.of()),
                RemoteClaimSyncResult.class));
    }

    /**
     * Tells the member their dues are paid once a payment completed them, never for one rolled back. Called only
     * where the dues were not paid before, so a report arriving again for a payment already counted says nothing new.
     */
    private void announcePaid(int stationId, FinanceDuesEntry entry) {
        var current = dues.findEntry(stationId, entry.id()).orElse(null);
        Integer memberId = current == null ? null : current.memberId();
        if (current == null || current.status() != DuesStatus.PAID || memberId == null) return;
        String kind = DuesKind.of(dues.findPlan(stationId, current.planId())).name();
        Transactions.afterCommit(
                () -> eventBus.publish(new DuesPaid(stationId, current.id(), memberId, current.planName(), kind)));
    }

    private Target reach(FinanceDuesEntry entry) {
        Integer id = entry.partnerAccountId();
        if (id == null) throw FinanceRefusal.DUES_TARGET_GONE.raise();
        return reach(id.intValue());
    }

    private Target reach(int partnerAccountId) {
        var mirror = partnerAccounts.findAccount(partnerAccountId).orElseThrow(FinanceRefusal.DUES_TARGET_GONE::raise);
        var partner = federation
                .findPartnerById(mirror.partnerId())
                .filter(row -> row.status() == FederationPartner.FederationStatus.ACTIVE)
                .orElseThrow(FinanceRefusal.DUES_TARGET_GONE::raise);
        return new Target(mirror, partner);
    }

    private Optional<FinancePartnerAccount> mirrorOf(FinanceDuesEntry entry) {
        Integer id = entry.partnerAccountId();
        return id == null ? Optional.empty() : partnerAccounts.findAccount(id);
    }

    private record Target(FinancePartnerAccount mirror, FederationPartner partner) {}
}
