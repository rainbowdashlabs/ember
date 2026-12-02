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

import java.util.List;

/**
 * Notifies the people who act on a new reimbursement about it: the bookkeepers of the account the member suggested,
 * or, without one or when nobody but the member keeps its books, whoever sorts the invoice inbox, which is the people who set up
 * the finances and the bookkeepers of every account. The member who filed it is left out.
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
        var bookkeepers = handlers.bookkeepers(event.stationId());
        Integer accountId = event.accountId();
        List<Integer> ofAccount = accountId == null
                ? List.of()
                : ReimbursementHandlers.keepersFor(bookkeepers, accountId, event.memberId());
        StationAudience audience = ofAccount.isEmpty()
                ? StationAudience.holders(event.stationId(), StationPermission.FINANCE_MANAGER)
                        .and(StationAudience.members(ReimbursementHandlers.anyBookkeeper(bookkeepers)))
                : StationAudience.members(ofAccount);
        notifier.notify(
                audience.except(event.memberId()),
                NotificationType.FINANCE_REIMBURSEMENT_SUBMITTED,
                NotificationData.of(
                        new NotificationParams.ReimbursementSubmitted(event.memberName(), event.description()),
                        NotificationLinks.financeReimbursements()),
                Delivery.EVERY_TIME);
    }
}
