/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.ReimbursementRejected;
import dev.chojo.ember.feature.finance.service.FormerClaimantMail;
import dev.chojo.ember.feature.mail.entity.ReimbursementMailStep;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Notifies a member their reimbursement was turned down, and why, here or at the partner station it was forwarded to. A
 * member who left while it ran gets a plain mail instead.
 */
@Singleton
public class ReimbursementRejectedHandler implements DomainEventHandler<ReimbursementRejected> {
    private final Notifier notifier;
    private final Provider<FormerClaimantMail> formerMail;

    @Inject
    public ReimbursementRejectedHandler(Notifier notifier, Provider<FormerClaimantMail> formerMail) {
        this.notifier = notifier;
        this.formerMail = formerMail;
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
        formerMail
                .get()
                .send(
                        event.stationId(),
                        event.reimbursementId(),
                        event.memberId(),
                        ReimbursementMailStep.REJECTED,
                        event.description(),
                        event.reason());
    }
}
