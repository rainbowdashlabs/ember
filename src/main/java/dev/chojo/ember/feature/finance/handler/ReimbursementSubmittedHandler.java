/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.ReimbursementSubmitted;
import dev.chojo.ember.feature.finance.service.ReimbursementHandlers;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Notifies whoever sorts reimbursements about a new one: the people who set up the finances and the bookkeepers of
 * every whole account. The member who filed it is left out.
 */
@Singleton
public class ReimbursementSubmittedHandler implements DomainEventHandler<ReimbursementSubmitted> {
    private final Notifier notifier;
    private final ReimbursementHandlers handlers;

    @Inject
    public ReimbursementSubmittedHandler(Notifier notifier, ReimbursementHandlers handlers) {
        this.notifier = notifier;
        this.handlers = handlers;
    }

    @Override
    public Class<ReimbursementSubmitted> eventType() {
        return ReimbursementSubmitted.class;
    }

    @Override
    public void handle(ReimbursementSubmitted event) {
        notifier.notify(
                sorters(handlers, event.stationId()).except(event.memberId()),
                NotificationType.FINANCE_REIMBURSEMENT_SUBMITTED,
                NotificationData.of(
                        new NotificationParams.ReimbursementSubmitted(event.memberName(), event.description()),
                        NotificationLinks.financeReimbursements()),
                Delivery.EVERY_TIME);
    }

    /**
     * Whoever sorts the reimbursements of a station: the holders of the finance manager permission and the
     * bookkeepers of any whole account.
     *
     * @param handlers  where the bookkeepers are read
     * @param stationId the station
     * @return the audience
     */
    static StationAudience sorters(ReimbursementHandlers handlers, int stationId) {
        return StationAudience.holders(stationId, StationPermission.FINANCE_MANAGER)
                .and(StationAudience.members(ReimbursementHandlers.anyBookkeeper(handlers.bookkeepers(stationId))));
    }
}
