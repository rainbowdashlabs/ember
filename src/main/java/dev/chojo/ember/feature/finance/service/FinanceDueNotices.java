/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.ClaimDirection;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Notifies the bookkeepers of invoices coming due: an incoming invoice three days before its due day, so it is paid in
 * time, and an outgoing one from the day after its due day while it is still open, so the money is asked after. Each
 * goes to the bookkeepers of the invoice's fund and of its whole account. Where nobody keeps either, it goes to the
 * holders of the finance manager permission without the invoice's number or party and with a link to the invoice list
 * instead of the invoice, since they may not read it. An
 * account a partner station shares is notified here only; its people at the partner station get no notice.
 * A claim is notified once per due day: changing the day notifies again. Drafts, cancelled invoices, the receipts of
 * reimbursements and dues, which have their own reminder, are left out, as is anything due longer ago than two weeks,
 * so a station that was moved or restored is not flooded with old notices. Stations whose finances are switched off
 * get no notice, and their invoices stay unmarked, so switching the finances on again notifies what is still due.
 */
@Singleton
public class FinanceDueNotices implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(FinanceDueNotices.class);
    private static final Duration START_DELAY = Duration.ofMinutes(4);
    private static final Duration INTERVAL = Duration.ofHours(1);
    /** How many days before its due day an incoming invoice is notified. */
    static final int INCOMING_LEAD_DAYS = 3;
    /** How many days after its due day an outgoing invoice is still notified, for runs that were missed. */
    static final int OUTGOING_REACH_DAYS = 14;

    private final FinanceClaimRepository claims;
    private final ReimbursementHandlers handlers;
    private final StationRepository stations;
    private final Notifier notifier;
    private final ModuleAvailability modules;

    @Inject
    public FinanceDueNotices(
            FinanceClaimRepository claims,
            ReimbursementHandlers handlers,
            StationRepository stations,
            Notifier notifier,
            ModuleAvailability modules) {
        this.claims = claims;
        this.modules = modules;
        this.handlers = handlers;
        this.stations = stations;
        this.notifier = notifier;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "finance-due-notices", Schedule.fixedDelay(START_DELAY, INTERVAL), () -> sweep(Instant.now())));
    }

    /**
     * Notifies the bookkeepers of every invoice that comes or came due at its station's day.
     *
     * @param now the moment
     * @return how many invoices were notified
     */
    public int sweep(Instant now) {
        var utc = LocalDate.ofInstant(now, ZoneOffset.UTC);
        var candidates = claims.dueNoticeCandidates(
                utc.minusDays(OUTGOING_REACH_DAYS + 1L), utc.plusDays(INCOMING_LEAD_DAYS + 1L));
        var zones = new HashMap<Integer, ZoneId>();
        var keepers = new HashMap<Integer, ReimbursementHandlers.Keepers>();
        var financeOn = new HashMap<Integer, Boolean>();
        int sent = 0;
        for (var claim : candidates) {
            try {
                if (!financeOn.computeIfAbsent(
                        claim.stationId(), stationId -> modules.isOn(stationId, StationModule.FINANCE))) {
                    continue;
                }
                var today = LocalDate.ofInstant(now, zones.computeIfAbsent(claim.stationId(), this::zoneOf));
                if (!due(claim, today)) continue;
                notifyHandlers(claim, keepers.computeIfAbsent(claim.stationId(), handlers::keepers));
                claims.markDueNoticeSent(claim.id());
                sent++;
            } catch (RuntimeException e) {
                log.warn("Claim {} sent no due notice this time", claim.id(), e);
            }
        }
        return sent;
    }

    /** Whether a claim is to be notified on a day: incoming from three days before its due day, outgoing after it. */
    static boolean due(FinanceClaim claim, LocalDate today) {
        var dueOn = Objects.requireNonNull(claim.dueOn(), "a candidate has a due day");
        if (claim.direction() == ClaimDirection.PAYABLE) {
            return !today.isBefore(dueOn.minusDays(INCOMING_LEAD_DAYS)) && !today.isAfter(dueOn);
        }
        return today.isAfter(dueOn) && !today.isAfter(dueOn.plusDays(OUTGOING_REACH_DAYS));
    }

    private void notifyHandlers(FinanceClaim claim, ReimbursementHandlers.Keepers keepers) {
        int accountId = Objects.requireNonNull(claim.accountId(), "a candidate is on an account");
        int invoiceId = Objects.requireNonNull(claim.invoiceId(), "a candidate belongs to an invoice");
        var members = new HashSet<Integer>(keepers.byAccount().getOrDefault(accountId, List.of()));
        Integer fundId = claim.fundId();
        if (fundId != null) members.addAll(keepers.byFund().getOrDefault(fundId, List.of()));
        boolean kept = !members.isEmpty();
        String name = !kept ? "" : claim.label().isBlank() ? claim.partyName() : claim.label();
        notifier.notify(
                kept
                        ? StationAudience.members(members)
                        : StationAudience.holders(claim.stationId(), StationPermission.FINANCE_MANAGER),
                NotificationType.FINANCE_INVOICE_DUE,
                NotificationData.of(
                        new NotificationParams.InvoiceDue(
                                name,
                                Objects.requireNonNull(claim.dueOn()),
                                claim.direction() == ClaimDirection.PAYABLE),
                        kept ? NotificationLinks.financeInvoice(invoiceId) : NotificationLinks.financeInvoices()),
                Delivery.EVERY_TIME);
    }

    private ZoneId zoneOf(int stationId) {
        return StationFormat.timezoneOf(stations.findById(stationId).orElse(null));
    }
}
