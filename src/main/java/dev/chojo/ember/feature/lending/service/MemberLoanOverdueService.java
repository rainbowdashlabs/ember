/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Notifies a member, and the station's lending managers, once when gear the member borrowed is out past its last
 * day.
 *
 * <p>The station's day decides, so the notice goes out the day after the last day wherever the station is. A loan
 * is marked before anything is sent: a notice that fails is not sent again, which keeps it to once. The return
 * reminders a station sends its partners keep their own mark and are not touched.
 *
 * <p>The member and their guardians are led to the member's gear, where the borrowed pieces show as overdue: every
 * member reaches that page, while the pages of lending need a lending right a member or a guardian may not hold.
 * The lending managers are led to the loan itself; a manager who is the member or one of their guardians already
 * has the notice once and is left out of the managers' one.
 */
@Singleton
public class MemberLoanOverdueService implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(MemberLoanOverdueService.class);

    /** How often overdue loans are looked for, so the notice follows the turn of a station's day within hours. */
    private static final Duration SWEEP = Duration.ofHours(6);

    private final LendingRepository repository;
    private final StationRepository stationRepository;
    private final StationService stationService;
    private final StationMemberRepository members;
    private final Notifier notifier;

    @Inject
    public MemberLoanOverdueService(
            LendingRepository repository,
            StationRepository stationRepository,
            StationService stationService,
            StationMemberRepository members,
            Notifier notifier) {
        this.repository = repository;
        this.stationRepository = stationRepository;
        this.stationService = stationService;
        this.members = members;
        this.notifier = notifier;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "lending-member-overdue", Schedule.fixedDelay(Duration.ofMinutes(7), SWEEP), this::sweep));
    }

    /**
     * Notifies of every member's loan that is overdue and was not notified of yet. Never lets an exception escape,
     * because the scheduler would stop running a task that threw.
     */
    void sweep() {
        List<LendingRequest> due;
        try {
            due = repository.findMemberLoansOverdueUnnotified();
        } catch (RuntimeException e) {
            log.error("Overdue member loans could not be read", e);
            return;
        }
        for (var loan : due) {
            try {
                notifyOverdue(loan);
            } catch (RuntimeException e) {
                log.error("Overdue notice for loan {} could not be sent", loan.id(), e);
            }
        }
    }

    private void notifyOverdue(LendingRequest loan) {
        Integer memberId = loan.borrowerMemberId();
        if (memberId == null) return;
        var lender = stationRepository.findHereByUid(loan.owningStationUid()).orElse(null);
        if (lender == null || !stationService.isModuleEnabled(lender.id(), StationModule.INVENTORY_LENDING)) return;
        if (!repository.markOverdueNotified(loan.id())) return;

        var params = new NotificationParams.LendingMemberLoanOverdue(
                Objects.requireNonNullElse(loan.borrowerName(), ""), loan.requestedDateTo());
        notifier.notify(
                StationAudience.member(memberId),
                NotificationType.LENDING_MEMBER_LOAN_OVERDUE,
                NotificationData.of(params, NotificationLinks.ownInventory()),
                Delivery.EVERY_TIME);
        notifier.notify(
                StationAudience.guardiansOf(List.of(memberId)),
                NotificationType.LENDING_MEMBER_LOAN_OVERDUE,
                NotificationData.of(params, NotificationLinks.managedInventory(memberId)),
                Delivery.EVERY_TIME);
        var managers = StationAudience.holders(lender.id(), StationPermission.INVENTORY_LENDING_MANAGER)
                .except(memberId);
        for (var guardian : members.findManagers(memberId)) managers = managers.except(guardian.id());
        notifier.notify(
                managers,
                NotificationType.LENDING_MEMBER_LOAN_OVERDUE,
                NotificationData.of(params, NotificationLinks.lendingRequest(loan.id())),
                Delivery.EVERY_TIME);
    }
}
