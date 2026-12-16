/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.DuesOverdue;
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
 * Reminds each member still owing under a period after its due date what is left and where to pay it: the amount,
 * the payee, the IBAN and the purpose with the reference, and a link to their own finances where the payment code
 * waits.
 */
@Singleton
public class DuesOverdueHandler implements DomainEventHandler<DuesOverdue> {
    private final Notifier notifier;

    @Inject
    public DuesOverdueHandler(Notifier notifier) {
        this.notifier = notifier;
    }

    @Override
    public Class<DuesOverdue> eventType() {
        return DuesOverdue.class;
    }

    @Override
    public void handle(DuesOverdue event) {
        for (var owed : event.owed()) {
            var params = new NotificationParams.DuesOwed(
                    event.planName(), event.kind(), owed.amountCents(), owed.payee(), owed.iban(), owed.purpose());
            notifier.notify(
                    StationAudience.member(owed.memberId()),
                    NotificationType.FINANCE_DUES_OVERDUE,
                    NotificationData.of(params, NotificationLinks.ownFinances()),
                    Delivery.EVERY_TIME);
        }
    }
}
