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

/**
 * Notifies each member who owes dues under a plan what they owe and where to pay it: the amount, the payee, the IBAN
 * and the purpose with the reference, and a link to their own finances where the payment code waits.
 */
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
        for (var owed : event.owed()) {
            var params = new NotificationParams.DuesOwed(
                    event.planName(), event.kind(), owed.amountCents(), owed.payee(), owed.iban(), owed.purpose());
            notifier.notify(
                    StationAudience.member(owed.memberId()),
                    NotificationType.FINANCE_DUES_OWED,
                    NotificationData.of(params, NotificationLinks.ownFinances()),
                    Delivery.EVERY_TIME);
        }
    }
}
