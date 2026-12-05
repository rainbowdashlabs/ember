/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.ReimbursementRejected;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Notifies a member their reimbursement was turned down, and why. */
@Singleton
public class ReimbursementRejectedHandler implements DomainEventHandler<ReimbursementRejected> {
    private final Notifier notifier;

    @Inject
    public ReimbursementRejectedHandler(Notifier notifier) {
        this.notifier = notifier;
    }

    @Override
    public Class<ReimbursementRejected> eventType() {
        return ReimbursementRejected.class;
    }

    @Override
    public void handle(ReimbursementRejected event) {
        notifier.notify(
                StationAudience.member(event.memberId()),
                NotificationType.FINANCE_REIMBURSEMENT_REJECTED,
                NotificationData.of(
                        new NotificationParams.ReimbursementRejected(event.description(), event.reason()),
                        NotificationLinks.ownFinances()),
                Delivery.EVERY_TIME);
    }
}
