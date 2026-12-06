/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.DuesOwed;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Notifies members that they owe dues under a plan, with a link to their own finances where the payment code waits. */
@Singleton
public class DuesOwedHandler implements DomainEventHandler<DuesOwed> {
    private final Notifier notifier;

    @Inject
    public DuesOwedHandler(Notifier notifier) {
        this.notifier = notifier;
    }

    @Override
    public Class<DuesOwed> eventType() {
        return DuesOwed.class;
    }

    @Override
    public void handle(DuesOwed event) {
        notifier.notify(
                StationAudience.members(event.memberIds()),
                NotificationType.FINANCE_DUES_OWED,
                NotificationData.of(new NotificationParams.DuesOwed(event.planName()), NotificationLinks.ownFinances()),
                Delivery.EVERY_TIME);
    }
}
