/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.DuesPaid;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Notifies a member that their dues are paid in full. */
@Singleton
public class DuesPaidHandler implements DomainEventHandler<DuesPaid> {
    private final Notifier notifier;

    @Inject
    public DuesPaidHandler(Notifier notifier) {
        this.notifier = notifier;
    }

    @Override
    public Class<DuesPaid> eventType() {
        return DuesPaid.class;
    }

    @Override
    public void handle(DuesPaid event) {
        notifier.notify(
                StationAudience.member(event.memberId()),
                NotificationType.FINANCE_DUES_PAID,
                NotificationData.of(
                        new NotificationParams.DuesPaid(event.planName(), event.kind()),
                        NotificationLinks.ownFinances()),
                Delivery.EVERY_TIME);
    }
}
