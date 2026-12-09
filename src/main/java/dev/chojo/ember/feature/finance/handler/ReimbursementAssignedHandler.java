/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.ReimbursementAssigned;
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
 * Notifies the people an assigned reimbursement lands with: the bookkeepers of its fund, or else of its whole account,
 * and where nobody but the member who filed it keeps either, whoever sorts reimbursements. The member who filed it and
 * the one who assigned it are left out.
 */
@Singleton
public class ReimbursementAssignedHandler implements DomainEventHandler<ReimbursementAssigned> {
    private final Notifier notifier;
    private final ReimbursementHandlers handlers;

    @Inject
    public ReimbursementAssignedHandler(Notifier notifier, ReimbursementHandlers handlers) {
        this.notifier = notifier;
        this.handlers = handlers;
    }

    @Override
    public Class<ReimbursementAssigned> eventType() {
        return ReimbursementAssigned.class;
    }

    @Override
    public void handle(ReimbursementAssigned event) {
        var landing =
                handlers.keepers(event.stationId()).landsWith(event.accountId(), event.fundId(), event.memberId());
        var audience = landing.isEmpty()
                ? ReimbursementSubmittedHandler.sorters(handlers, event.stationId())
                : StationAudience.members(landing);
        notifier.notify(
                audience.except(event.memberId()).except(event.assignedBy()),
                NotificationType.FINANCE_REIMBURSEMENT_ASSIGNED,
                NotificationData.of(
                        new NotificationParams.ReimbursementSubmitted(event.memberName(), event.description()),
                        NotificationLinks.financeReimbursements()),
                Delivery.EVERY_TIME);
    }
}
