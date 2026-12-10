/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.ForwardedReimbursementMoved;
import dev.chojo.ember.feature.finance.service.FormerClaimantMail;
import dev.chojo.ember.feature.mail.entity.ReimbursementMailStep;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Notifies a member their reimbursement was approved or paid when the partner station it was forwarded to reports it,
 * as a reimbursement handled here notifies them. A member who left while it ran gets a plain mail instead.
 */
@Singleton
public class ForwardedReimbursementMovedHandler implements DomainEventHandler<ForwardedReimbursementMoved> {
    private final Notifier notifier;
    private final Provider<FormerClaimantMail> formerMail;

    @Inject
    public ForwardedReimbursementMovedHandler(Notifier notifier, Provider<FormerClaimantMail> formerMail) {
        this.notifier = notifier;
        this.formerMail = formerMail;
    }

    @Override
    public Class<ForwardedReimbursementMoved> eventType() {
        return ForwardedReimbursementMoved.class;
    }

    @Override
    public void handle(ForwardedReimbursementMoved event) {
        ReimbursementProgressNotice.send(
                notifier,
                event.memberId(),
                event.paid()
                        ? NotificationType.FINANCE_REIMBURSEMENT_PAID
                        : NotificationType.FINANCE_REIMBURSEMENT_APPROVED,
                event.description());
        formerMail
                .get()
                .send(
                        event.stationId(),
                        event.reimbursementId(),
                        event.memberId(),
                        event.paid() ? ReimbursementMailStep.PAID : ReimbursementMailStep.APPROVED,
                        event.description(),
                        "");
    }
}
